package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.constant.ErrorCode;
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

    /** 秒杀订单号时间部分格式 */
    private static final DateTimeFormatter ORDER_NO_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 秒杀订单数据访问 */
    private final SeckillOrderMapper seckillOrderMapper;
    /** 秒杀商品数据访问 */
    private final SeckillSkuMapper seckillSkuMapper;
    /** 商品 SKU 数据访问 */
    private final SkuMapper skuMapper;
    /** 商品 SPU 数据访问 */
    private final SpuMapper spuMapper;
    /** 收货地址数据访问 */
    private final AddressMapper addressMapper;
    /** 订单数据访问 */
    private final OrderMapper orderMapper;

    /**
     * 处理一条秒杀下单消息：幂等检查、扣减秒杀库存、创建订单与明细。
     * 同一 requestId 已成功时直接返回原订单号，未成功则视为重复抢购；
     * 库存以数据库条件扣减为准，扣减失败说明已售罄；整个过程在同一事务内，任一步失败全部回滚。
     *
     * @param message 秒杀请求消息
     * @return 创建成功或已存在的订单 ID
     */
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

        // 2. 秒杀库存在活动创建时已从普通 SKU 划走，这里不再预占原 SKU 库存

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

    /**
     * 按请求 ID 查询秒杀单记录，供轮询与补偿判断当前处理状态。
     *
     * @param requestId 秒杀请求 ID
     * @return 秒杀单记录，不存在时返回 null
     */
    public SeckillOrder findByRequestId(String requestId) {
        return seckillOrderMapper.selectByRequestId(requestId);
    }

    /**
     * 加载商品 SPU，不存在或已逻辑删除时抛出业务异常。
     *
     * @param spuId 商品 SPU ID
     * @return 有效状态的 SPU
     */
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

    /**
     * 组装秒杀订单：以秒杀价作为应付金额，原价与秒杀价的差额记为优惠，
     * 运费沿用商品自身的包邮规则；无可用地址时用占位信息兜底，保证下单流程不中断。
     *
     * @param userId       买家 ID
     * @param spu          商品 SPU
     * @param sku          商品 SKU
     * @param seckillPrice 秒杀单价
     * @return 待落库的订单对象
     */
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

    /**
     * 选择收货地址：优先取默认地址，没有默认地址时取列表第一条，列表为空返回 null。
     *
     * @param userId 买家 ID
     * @return 选中的收货地址，无地址时为 null
     */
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

    /**
     * 生成秒杀订单号：SK + 时间戳（yyyyMMddHHmmss）+ 6 位随机数。
     *
     * @return 订单号
     */
    private String generateOrderNo() {
        return "SK" + LocalDateTime.now().format(ORDER_NO_FORMAT)
                + String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
    }

    /**
     * 空串兜底：null 转为空字符串，便于地址片段直接拼接。
     *
     * @param value 原始字符串
     * @return 非 null 的字符串
     */
    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
