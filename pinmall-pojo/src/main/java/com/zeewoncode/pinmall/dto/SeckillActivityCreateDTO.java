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

    /** 活动名称 */
    @NotBlank(message = "活动名称不能为空")
    private String title;

    /** 活动开始时间 */
    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    /** 活动结束时间 */
    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    /** 参与秒杀的商品项列表 */
    @Valid
    @NotEmpty(message = "至少选择一个秒杀商品")
    private List<SeckillItemCreateDTO> items;
}
