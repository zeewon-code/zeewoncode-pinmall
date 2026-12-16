package com.zeewoncode.pinmall.dto;

import com.zeewoncode.pinmall.validation.InValues;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 退款申请请求参数
 */
@Data
public class RefundApplyDTO implements Serializable {

    /**
     * 1仅退款 2退货退款；不传时由订单状态自动判断
     */
    private Integer refundType;

    /** 退款原因类型 */
    @InValues(value = {1,2,3,4}, message = "类型不合法")
    private Integer reasonType;

    /** 退款原因补充描述 */
    @Size(max = 255, message = "原因描述不能超过255个字符")
    private String reasonDesc;

    /**
     * 退货退款时必填，按订单明细选择退货商品和数量
     */
    @Valid
    @Size(max = 50, message = "一次最多选择50个商品明细")
    private List<RefundItemDTO> items;
}
