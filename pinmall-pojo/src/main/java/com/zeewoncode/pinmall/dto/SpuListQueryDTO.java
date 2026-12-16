package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 商品列表查询请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SpuListQueryDTO implements Serializable {

        private Long categoryId; //二级分类筛选
        private Long merchantId; //店铺筛选
        @Pattern(regexp = "^\\S+$", message = "标题不能包含任何空白字符")
        private String keyword; //标题模糊搜索

        @DecimalMin(value = "0", message = "最低价不能小于0")
        @Digits(integer = 8, fraction = 2, message = "价格最多两位小数")
        private BigDecimal minPrice; //最低价筛选

        @DecimalMin(value = "0", message = "最高价不能小于0")
        @Digits(integer = 8, fraction = 2, message = "价格最多两位小数")
        private BigDecimal maxPrice; //最高价筛选

        @Min(value = 0, message = "最低销量不能小于0")
        private Integer minSales; //最低销量筛选

        @Min(value = 0, message = "最高销量不能小于0")
        private Integer maxSales; //最高销量筛选
        /**
         * 排序方式: sales, priceAsc, priceDesc, newest
         * 默认值: sales
         */

        @Builder.Default
        private String sort = "sales";
        /** 页码，从 1 开始 */
        @Builder.Default
        private Integer page = 1;
        /** 每页条数 */
        @Builder.Default
        private Integer pageSize = 10;
}
