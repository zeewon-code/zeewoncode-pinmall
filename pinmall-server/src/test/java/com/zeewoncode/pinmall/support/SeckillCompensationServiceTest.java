package com.zeewoncode.pinmall.support;

import com.zeewoncode.pinmall.cache.SeckillResultCache;
import com.zeewoncode.pinmall.cache.SeckillStockService;
import com.zeewoncode.pinmall.dto.SeckillOrderMessage;
import com.zeewoncode.pinmall.entity.SeckillOrder;
import com.zeewoncode.pinmall.mapper.SeckillOrderMapper;
import com.zeewoncode.pinmall.vo.SeckillResultVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeckillCompensationServiceTest {

    private static final String REQUEST_ID = "req-1234567890abcdef";
    private static final Long USER_ID = 1001L;
    private static final Long ACTIVITY_ID = 20L;
    private static final Long SECKILL_SKU_ID = 10L;
    private static final Long ORDER_ID = 500L;

    @Mock
    private SeckillOrderMapper seckillOrderMapper;
    @Mock
    private SeckillResultCache resultCache;
    @Mock
    private SeckillStockService stockService;

    private SeckillCompensationService service;

    @BeforeEach
    void setUp() {
        service = new SeckillCompensationService(seckillOrderMapper, resultCache, stockService);
    }

    @Test
    void markFailedKeepsSuccessResultWhenRecordAlreadySucceeded() {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(
                SeckillOrder.builder()
                        .requestId(REQUEST_ID)
                        .userId(USER_ID)
                        .status(1)
                        .orderId(ORDER_ID)
                        .build());

        service.markFailed(message(), "库存不足");

        SeckillResultVO saved = captureSavedResult();
        assertThat(saved.getStatus()).isEqualTo(SeckillResultVO.SUCCESS);
        assertThat(saved.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        verify(seckillOrderMapper, never()).markFailed(anyString(), anyString());
        verify(seckillOrderMapper, never()).insertFailed(any(SeckillOrder.class));
        verifyNoInteractions(stockService);
    }

    @Test
    void markFailedMarksProcessingRecordFailedAndRollsBackAfterCommit() {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(
                SeckillOrder.builder()
                        .requestId(REQUEST_ID)
                        .userId(USER_ID)
                        .status(0)
                        .build());
        when(seckillOrderMapper.markFailed(REQUEST_ID, "库存不足")).thenReturn(1);

        service.markFailed(message(), "库存不足");

        verify(seckillOrderMapper).markFailed(REQUEST_ID, "库存不足");
        SeckillResultVO saved = captureSavedResult();
        assertThat(saved.getStatus()).isEqualTo(SeckillResultVO.FAILED);
        assertThat(saved.getFailReason()).isEqualTo("库存不足");
        assertThat(saved.getUserId()).isEqualTo(USER_ID);
        verify(stockService).rollbackAfterCommit(SECKILL_SKU_ID, USER_ID);
    }

    @Test
    void markFailedDoesNotRollbackAgainWhenProcessingUpdateLoses() {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(
                SeckillOrder.builder()
                        .requestId(REQUEST_ID)
                        .userId(USER_ID)
                        .status(0)
                        .build());
        when(seckillOrderMapper.markFailed(REQUEST_ID, "库存不足")).thenReturn(0);

        service.markFailed(message(), "库存不足");

        verifyNoInteractions(stockService);
    }

    @Test
    void markFailedDoesNotRollbackFailedRecordTwice() {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(
                SeckillOrder.builder()
                        .requestId(REQUEST_ID)
                        .userId(USER_ID)
                        .status(2)
                        .failReason("库存不足")
                        .build());

        service.markFailed(message(), "库存不足");

        verify(seckillOrderMapper, never()).markFailed(anyString(), anyString());
        verify(seckillOrderMapper, never()).insertFailed(any(SeckillOrder.class));
        SeckillResultVO saved = captureSavedResult();
        assertThat(saved.getStatus()).isEqualTo(SeckillResultVO.FAILED);
        verifyNoInteractions(stockService);
    }

    @Test
    void markFailedInsertsFailedRecordAndRollsBackWhenNoRecordExists() {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(null);
        when(seckillOrderMapper.insertFailed(any(SeckillOrder.class))).thenReturn(1);

        service.markFailed(message(), "库存不足");

        ArgumentCaptor<SeckillOrder> recordCaptor = ArgumentCaptor.forClass(SeckillOrder.class);
        verify(seckillOrderMapper).insertFailed(recordCaptor.capture());
        SeckillOrder record = recordCaptor.getValue();
        assertThat(record.getRequestId()).isEqualTo(REQUEST_ID);
        assertThat(record.getUserId()).isEqualTo(USER_ID);
        assertThat(record.getActivityId()).isEqualTo(ACTIVITY_ID);
        assertThat(record.getSeckillSkuId()).isEqualTo(SECKILL_SKU_ID);
        assertThat(record.getStatus()).isEqualTo(2);
        assertThat(record.getFailReason()).isEqualTo("库存不足");
        verify(stockService).rollbackAfterCommit(SECKILL_SKU_ID, USER_ID);
        assertThat(captureSavedResult().getStatus()).isEqualTo(SeckillResultVO.FAILED);
    }

    @Test
    void markFailedSkipsRollbackWhenFailedRecordAlreadyExistsConcurrently() {
        when(seckillOrderMapper.selectByRequestId(REQUEST_ID)).thenReturn(null);
        when(seckillOrderMapper.insertFailed(any(SeckillOrder.class)))
                .thenThrow(new DuplicateKeyException("duplicate request_id"));

        service.markFailed(message(), "库存不足");

        verifyNoInteractions(stockService);
        assertThat(captureSavedResult().getFailReason()).isEqualTo("库存不足");
    }

    @Test
    void markSuccessUpdatesRecordAndCachesSuccessResult() {
        service.markSuccess(message(), ORDER_ID);

        verify(seckillOrderMapper).markSuccess(REQUEST_ID, ORDER_ID);
        SeckillResultVO saved = captureSavedResult();
        assertThat(saved.getStatus()).isEqualTo(SeckillResultVO.SUCCESS);
        assertThat(saved.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(saved.getRequestId()).isEqualTo(REQUEST_ID);
        verifyNoInteractions(stockService);
    }

    private SeckillResultVO captureSavedResult() {
        ArgumentCaptor<SeckillResultVO> captor = ArgumentCaptor.forClass(SeckillResultVO.class);
        verify(resultCache).save(captor.capture());
        return captor.getValue();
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
}
