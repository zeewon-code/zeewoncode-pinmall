package com.zeewoncode.pinmall.dto;

import com.zeewoncode.pinmall.validation.InValues;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 商品上下架状态修改请求参数
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SpuStatusDTO implements Serializable {

    /** 商品上下架状态 */
    @NotNull(message = "状态不能为空")
    @InValues(value = {0, 1}, message = "状态必须是0或1")
    private Integer status;
}
