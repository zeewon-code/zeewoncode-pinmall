package com.zeewoncode.pinmall.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端创建秒杀活动
 */
@Data
public class SeckillActivityCreateDTO {

    @NotBlank(message = "活动名称不能为空")
    private String title;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    @Valid
    @NotEmpty(message = "至少选择一个秒杀商品")
    private List<SeckillItemCreateDTO> items;
}
