package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 秒杀请求
 */
@Data
public class SeckillRequestDTO {

    /** 秒杀商品项 ID */
    @NotNull(message = "秒杀商品不能为空")
    private Long seckillSkuId;

    /** 请求唯一标识，用于幂等与结果查询 */
    @NotBlank(message = "requestId 不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9-]{16,64}$", message = "requestId 格式错误")
    private String requestId;
}
