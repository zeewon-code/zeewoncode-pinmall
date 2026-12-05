package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 管理端修改活动状态
 */
@Data
public class SeckillStatusDTO {

    @NotNull(message = "状态不能为空")
    private Integer status;
}
