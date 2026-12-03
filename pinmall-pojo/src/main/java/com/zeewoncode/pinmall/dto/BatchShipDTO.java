package com.zeewoncode.pinmall.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class BatchShipDTO {

    @NotEmpty(message = "请选择要发货的订单")
    @Size(max = 50, message = "一次最多发货50单")
    @Valid
    private List<BatchShipItemDTO> items;
}
