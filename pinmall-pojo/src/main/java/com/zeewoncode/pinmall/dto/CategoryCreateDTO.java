package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;

/**
 * 新增商品分类请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CategoryCreateDTO implements Serializable {

    /** 父分类 ID */
    @NotNull(message = "分类id不能为空")
    private Long parentId;
    /** 分类名称 */
    @NotBlank(message = "分类名称不能为空")
    private String name;
    private Integer sort; // 排序基准，越小越靠前
}
