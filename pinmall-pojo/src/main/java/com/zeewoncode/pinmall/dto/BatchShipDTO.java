package com.zeewoncode.pinmall.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 批量发货请求参数
 */
@Data
public class BatchShipDTO {

    /** 批量发货明细列表 */
    @NotEmpty(message = "请选择要发货的订单")
    @Size(max = 50, message = "一次最多发货50单")
    @Valid
    private List<BatchShipItemDTO> items;
}
