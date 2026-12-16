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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeckillOrderServiceTest {

    private static final String REQUEST_ID = "req-1234567890abcdef";
    private static final Long USER_ID = 1001L;
    private static final Long ACTIVITY_ID = 20L;
    private static final Long SECKILL_SKU_ID = 10L;
    private static final Long SKU_ID = 1L;
    private static final Long SPU_ID = 2L;
    private static final Long ORDER_ID = 500L;

    @Mock
    private SeckillOrderMapper seckillOrderMapper;
    @Mock
    private SeckillSkuMapper seckillSkuMapper;
    @Mock
    private SkuMapper skuMapper;
    @Mock
    private SpuMapper spuMapper;
    @Mock
    private AddressMapper addressMapper;
    @Mock
    private OrderMapper orderMapper;

    private SeckillOrderService service;

    @BeforeEach
    void setUp() {
        service = new SeckillOrderService(seckillOrderMapper, seckillSkuMapper,
                skuMapper, spuMapper, addressMapper, orderMapper);
    }

    @Test
    void newRequestCreatesOrderWithSeckillPriceAndFreeShipping() {
        stubNewOrder(1, new BigDecimal("8.50"), null, new BigDecimal("79.90"));
        when(seckillSkuMapper.deductStock(SECKILL_SKU_ID)).thenReturn(1);
        when(addressMapper.selectAddressesByUserId(USER_ID)).thenReturn(List.of(
                address(1L, 0), address(3L, 1)));
        when(orderMapper.insert(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(ORDER_ID);
            return 1;
        });
        when(orderMapper.insertOrderItems(anyList())).thenReturn(1);

        Long orderId = service.handle(message());

        assertThat(orderId).isEqualTo(ORDER_ID);
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderMapper).insert(orderCaptor.capture());
        Order order = orderCaptor.getValue();
        assertThat(order.getUserId()).isEqualTo(USER_ID);
        assertThat(order.getMerchantId()).isEqualTo(9L);
        assertThat(order.getAddressId()).isEqualTo(3L);
        assertThat(order.getReceiverName()).isEqualTo("默认收货人");
        assertThat(order.getReceiverAddress()).isEqualTo("广东省深圳市南山区科技路1号");
        assertThat(order.getTotalAmount()).isEqualByComparingTo("100.00");
        assertThat(order.getDiscountAmount()).isEqualByComparingTo("20.10");
        assertThat(order.getShippingFee()).isEqualByComparingTo("0.00");
        assertThat(order.getPayableAmount()).isEqualByComparingTo("79.90");
        assertThat(order.getStatus()).isEqualTo(0);
        assertThat(order.getOrderNo()).startsWith("SK");

        ArgumentCaptor<List<OrderItem>> itemCaptor = ArgumentCaptor.forClass(List.class);
        verify(orderMapper).insertOrderItems(itemCaptor.capture());
        assertThat(itemCaptor.getValue()).hasSize(1);
        OrderItem item = itemCaptor.getValue().get(0);
        assertThat(item.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(item.getSpuId()).isEqualTo(SPU_ID);
        assertThat(item.getSkuId()).isEqualTo(SKU_ID);
        assertThat(item.getTitle()).isEqualTo("测试商品");
        assertThat(item.getSpecs()).isEqualTo("红色 XL");
        assertThat(item.getImage()).isEqualTo("spu-main.jpg");
        assertThat(item.getPrice()).isEqualByComparingTo("79.90");
        assertThat(item.getQuantity()).isEqualTo(1);
        assertThat(item.getAmount()).isEqualByComparingTo("79.90");

        verify(seckillOrderMapper).insertProcessing(any(SeckillOrder.class));
        verify(seckillSkuMapper).deductStock(SECKILL_SKU_ID);
        verify(seckillOrderMapper).markSuccess(REQUEST_ID, ORDER_ID);
    }

    @Test
    void nonFreeShippingAppliesFeeAndPrefersSkuImageWithoutAddress() {
        stubNewOrder(0, new BigDecimal("8.50"), "sku.jpg", new BigDecimal("79.90"));
        when(seckillSkuMapper.deductStock(SECKILL_SKU_ID)).thenReturn(1);
        when(addressMapper.selectAddressesByUserId(USER_ID)).thenReturn(List.of());
        when(orderMapper.insert(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(ORDER_ID);
            return 1;
        });
        when(orderMapper.insertOrderItems(anyList())).thenReturn(1);

        service.handle(message());

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderMapper).insert(orderCaptor.capture());
        Order order = orderCaptor.getValue();
        assertThat(order.getAddressId()).isNull();
        assertThat(order.getReceiverName()).isEqualTo("秒杀用户");
        assertThat(order.getReceiverPhone()).isEqualTo("00000000000");
        assertThat(order.getReceiverAddress()).isEqualTo("未填写收货地址");
        assertThat(order.getShippingFee()).isEqualByComparingTo("8.50");
        assertThat(order.getPayableAmount()).isEqualByComparingTo("88.40");

        ArgumentCaptor<List<OrderItem>> itemCaptor = ArgumentCaptor.forClass(List.class);
        verify(orderMapper).insertOrderItems(itemCaptor.capture());
        assertThat(itemCaptor.getValue().get(0).getImage()).isEqualTo("sku.jpg");
    }

    @Test
    void sameRequestIdAlreadySucceededReturnsExistingOrderWithoutDeduction() {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(
                SeckillOrder.builder()
                        .requestId(REQUEST_ID)
                        .userId(USER_ID)
                        .status(1)
                        .orderId(ORDER_ID)
                        .build());

        Long orderId = service.handle(message());

        assertThat(orderId).isEqualTo(ORDER_ID);
        verify(seckillOrderMapper, never()).insertProcessing(any(SeckillOrder.class));
        verify(seckillOrderMapper, never()).markSuccess(any(), any());
        verifyNoInteractions(seckillSkuMapper, skuMapper, spuMapper, addressMapper, orderMapper);
    }

    @Test
    void existingFailedRequestIsRejectedAsDuplicate() {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(
                SeckillOrder.builder()
                        .requestId(REQUEST_ID)
                        .userId(USER_ID)
                        .status(2)
                        .failReason("库存不足")
                        .build());

        BaseException ex = catchThrowableOfType(
                () -> service.handle(message()), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_ALREADY_CLAIMED.getCode());
        verify(seckillOrderMapper, never()).insertProcessing(any(SeckillOrder.class));
        verifyNoInteractions(seckillSkuMapper, skuMapper, spuMapper, addressMapper, orderMapper);
    }

    @Test
    void databaseStockNotEnoughThrowsSoldOutException() {
        stubNewOrder(1, BigDecimal.ZERO, null, new BigDecimal("79.90"));
        when(seckillSkuMapper.deductStock(SECKILL_SKU_ID)).thenReturn(0);

        SeckillSoldOutException ex = catchThrowableOfType(
                () -> service.handle(message()), SeckillSoldOutException.class);

        assertThat(ex.getRequestId()).isEqualTo(REQUEST_ID);
        verify(orderMapper, never()).insert(any(Order.class));
        verify(orderMapper, never()).insertOrderItems(anyList());
    }

    @Test
    void orderInsertFailureThrowsBusinessError() {
        stubNewOrder(1, BigDecimal.ZERO, null, new BigDecimal("79.90"));
        when(seckillSkuMapper.deductStock(SECKILL_SKU_ID)).thenReturn(1);
        when(addressMapper.selectAddressesByUserId(USER_ID)).thenReturn(List.of());
        when(orderMapper.insert(any(Order.class))).thenReturn(0);

        BaseException ex = catchThrowableOfType(
                () -> service.handle(message()), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_ORDER_CREATE_FAILED.getCode());
        verify(orderMapper, never()).insertOrderItems(anyList());
        verify(seckillOrderMapper, never()).markSuccess(any(), any());
    }

    @Test
    void missingSeckillSkuThrowsBusinessError() {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(null);
        when(seckillSkuMapper.selectById(SECKILL_SKU_ID)).thenReturn(null);

        BaseException ex = catchThrowableOfType(
                () -> service.handle(message()), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.SECKILL_SKU_NOT_EXIST.getCode());
        verify(seckillOrderMapper, never()).insertProcessing(any(SeckillOrder.class));
        verify(seckillSkuMapper, never()).deductStock(anyLong());
        verifyNoInteractions(skuMapper, spuMapper, addressMapper, orderMapper);
    }

    private void stubNewOrder(int freeShipping, BigDecimal shippingFee,
                              String skuImage, BigDecimal seckillPrice) {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(null);
        when(seckillSkuMapper.selectById(SECKILL_SKU_ID)).thenReturn(
                SeckillSku.builder()
                        .id(SECKILL_SKU_ID)
                        .activityId(ACTIVITY_ID)
                        .skuId(SKU_ID)
                        .seckillPrice(seckillPrice)
                        .build());
        when(skuMapper.selectById(SKU_ID)).thenReturn(
                Sku.builder()
                        .id(SKU_ID)
                        .spuId(SPU_ID)
                        .specs("红色 XL")
                        .price(new BigDecimal("100.00"))
                        .image(skuImage)
                        .build());
        when(spuMapper.selectSpuByIds(List.of(SPU_ID))).thenReturn(List.of(
                Spu.builder()
                        .id(SPU_ID)
                        .merchantId(9L)
                        .title("测试商品")
                        .mainImage("spu-main.jpg")
                        .freeShipping(freeShipping)
                        .shippingFee(shippingFee)
                        .deletedFlag(0)
                        .build()));
    }

    private SeckillOrderMessage message() {
        return SeckillOrderMessage.builder()
                .requestId(REQUEST_ID)
                .userId(USER_ID)
                .activityId(ACTIVITY_ID)
                .seckillSkuId(SECKILL_SKU_ID)
                .timestamp(System.currentTimeMillis())
                .build();
    }

    private UserAddress address(Long id, int isDefault) {
        return UserAddress.builder()
                .id(id)
                .userId(USER_ID)
                .receiverName(isDefault == 1 ? "默认收货人" : "普通收货人")
                .receiverPhone(isDefault == 1 ? "13800000000" : "13900000000")
                .province("广东省")
                .city("深圳市")
                .district("南山区")
                .detail("科技路1号")
                .isDefault(isDefault)
                .build();
    }
}
