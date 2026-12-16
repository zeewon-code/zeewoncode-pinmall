package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 管理端修改活动状态
 */
@Data
public class SeckillStatusDTO {

    /** 秒杀活动状态 */
    @NotNull(message = "状态不能为空")
    private Integer status;
}
