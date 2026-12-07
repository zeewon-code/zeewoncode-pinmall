package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.dto.OrderItemDTO;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.entity.Order;
import com.zeewoncode.pinmall.entity.OrderItem;
import com.zeewoncode.pinmall.entity.SeckillOrder;
import com.zeewoncode.pinmall.entity.SeckillSku;
import com.zeewoncode.pinmall.entity.Sku;
import com.zeewoncode.pinmall.entity.Spu;
import com.zeewoncode.pinmall.entity.UserAddress;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.exception.SeckillSoldOutException;
import com.zeewoncode.pinmall.mapper.AddressMapper;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.mapper.SeckillSkuMapper;
import com.zeewoncode.pinmall.mapper.SkuMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 秒杀订单落库：幂等、数据库条件扣减、创建真实订单
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillOrderService {

    private static final DateTimeFormatter ORDER_NO_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillSkuMapper seckillSkuMapper;
    private final SkuMapper skuMapper;
    private final SpuMapper spuMapper;
    private final AddressMapper addressMapper;
    private final OrderMapper orderMapper;

    @Transactional(rollbackFor = Exception.class)
    public Long handle(SeckillOrderMessage message) {
        SeckillOrder existing = seckillOrderMapper
                .selectByRequestId(message.getRequestId());
        if (existing != null) {
            if (Integer.valueOf(1).equals(existing.getStatus())) {
                return existing.getOrderId();
            }
            throw new BaseException(ErrorCode.SECKILL_ALREADY_CLAIMED);
        }

        SeckillSku seckillSku = seckillSkuMapper.selectById(message.getSeckillSkuId());
        if (seckillSku == null) {
            throw new BaseException(ErrorCode.SECKILL_SKU_NOT_EXIST);
        }
        Sku sku = skuMapper.selectById(seckillSku.getSkuId());
        if (sku == null) {
            throw new BaseException(ErrorCode.SECKILL_SKU_NOT_EXIST);
        }
        Spu spu = loadSpu(sku.getSpuId());

        SeckillOrder record = SeckillOrder.builder()
                .requestId(message.getRequestId())
                .userId(message.getUserId())
                .activityId(message.getActivityId())
                .seckillSkuId(message.getSeckillSkuId())
                .status(0)
                .build();
        seckillOrderMapper.insertProcessing(record);

        // 1. 秒杀库存条件扣减
        if (seckillSkuMapper.deductStock(message.getSeckillSkuId()) != 1) {
            throw new SeckillSoldOutException(message.getRequestId());
        }

        // 2. 预占原 SKU 库存，复用现有取消/超时释放逻辑
        int locked = skuMapper.lockStock(List.of(
                OrderItemDTO.builder()
                        .skuId(sku.getId())
                        .quantity(1)
                        .build()));
        if (locked < 1) {
            throw new SeckillSoldOutException(message.getRequestId());
        }

        // 3. 创建订单和明细
        Order order = buildOrder(message.getUserId(), spu, sku, seckillSku.getSeckillPrice());
        if (orderMapper.insert(order) != 1) {
            throw new BaseException(ErrorCode.SECKILL_ORDER_CREATE_FAILED);
        }

        OrderItem item = OrderItem.builder()
                .orderId(order.getId())
                .spuId(spu.getId())
                .skuId(sku.getId())
                .title(spu.getTitle())
                .specs(sku.getSpecs() == null ? "" : sku.getSpecs())
                .image(sku.getImage() != null ? sku.getImage() : spu.getMainImage())
                .price(seckillSku.getSeckillPrice())
                .quantity(1)
                .amount(seckillSku.getSeckillPrice())
                .build();
        if (orderMapper.insertOrderItems(List.of(item)) != 1) {
            throw new BaseException(ErrorCode.SECKILL_ORDER_CREATE_FAILED);
        }

        seckillOrderMapper.markSuccess(message.getRequestId(), order.getId());
        log.info("秒杀订单创建成功, requestId={}, orderId={}",
                message.getRequestId(), order.getId());
        return order.getId();
    }

    public SeckillOrder findByRequestId(String requestId) {
        return seckillOrderMapper.selectByRequestId(requestId);
    }

    private Spu loadSpu(Long spuId) {
        List<Spu> spus = spuMapper.selectSpuByIds(List.of(spuId));
        if (spus == null || spus.isEmpty()) {
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        }
        Spu spu = spus.get(0);
        if (!Integer.valueOf(0).equals(spu.getDeletedFlag())) {
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        }
        return spu;
    }

    private Order buildOrder(Long userId, Spu spu, Sku sku, BigDecimal seckillPrice) {
        UserAddress address = pickAddress(userId);
        BigDecimal original = sku.getPrice();
        BigDecimal discount = original.subtract(seckillPrice);
        if (discount.compareTo(BigDecimal.ZERO) < 0) {
            discount = BigDecimal.ZERO;
        }
        // 秒杀商品同样按商品设置的包邮规则计算运费
        BigDecimal shippingFee = Integer.valueOf(1).equals(spu.getFreeShipping())
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : (spu.getShippingFee() == null ? BigDecimal.ZERO : spu.getShippingFee())
                        .setScale(2, RoundingMode.HALF_UP);

        String receiverName = address == null ? "秒杀用户" : address.getReceiverName();
        String receiverPhone = address == null ? "00000000000" : address.getReceiverPhone();
        String receiverAddress = address == null
                ? "未填写收货地址"
                : String.join("",
                nullSafe(address.getProvince()),
                nullSafe(address.getCity()),
                nullSafe(address.getDistrict()),
                nullSafe(address.getDetail()));

        return Order.builder()
                .orderNo(generateOrderNo())
                .userId(userId)
                .merchantId(spu.getMerchantId())
                .addressId(address == null ? null : address.getId())
                .receiverName(receiverName)
                .receiverPhone(receiverPhone)
                .receiverAddress(receiverAddress)
                .totalAmount(original)
                .discountAmount(discount)
                .shippingFee(shippingFee)
                .payableAmount(seckillPrice.add(shippingFee)
                        .setScale(2, RoundingMode.HALF_UP))
                .status(0)
                .build();
    }

    private UserAddress pickAddress(Long userId) {
        List<UserAddress> addresses = addressMapper.selectAddressesByUserId(userId);
        if (addresses == null || addresses.isEmpty()) {
            return null;
        }
        return addresses.stream()
                .filter(a -> Integer.valueOf(1).equals(a.getIsDefault()))
                .findFirst()
                .orElse(addresses.get(0));
    }

    private String generateOrderNo() {
        return "SK" + LocalDateTime.now().format(ORDER_NO_FORMAT)
                + String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
