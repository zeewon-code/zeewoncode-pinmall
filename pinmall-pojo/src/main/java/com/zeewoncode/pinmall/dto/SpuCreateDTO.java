package com.zeewoncode.pinmall.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 新增商品（SPU）请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SpuCreateDTO implements Serializable {

    /** 所属商品分类 ID */
    @NotNull(message = "分类ID不能为空")
    private Long categoryId;
    /** 商品标题 */
    @NotBlank(message = "标题不能为空")
    @Pattern(regexp = "^\\S+$", message = "昵称不能包含任何空白字符")
    @Size(min = 1, max = 10, message = "昵称长度在1到10个字符之间")
    private String title;
    /** 商品副标题 */
    @Pattern(regexp = "^\\S+$", message = "昵称不能包含任何空白字符")
    @Size(min = 1, max = 10, message = "昵称长度在1到10个字符之间")
    private String subtitle;
    /** 商品主图地址 */
    private String mainImage;
    /** 商品轮播图地址列表 */
    private List<String> images;
    /** 商品详情内容 */
    private String details;
    private Integer freeShipping; // 是否包邮 1是 0否
    private BigDecimal shippingFee; // 不包邮时的固定运费
    /** 商品规格（SKU）列表，至少包含 1 个 */
    @Valid
    @NotEmpty(message = "所创建的规格至少为1个")
    private List<SkuDTO> skus;
}
