package com.zeewoncode.pinmall.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 商品创建结果展示对象
 */
@Data
@NoArgsConstructor
@Builder
@AllArgsConstructor
public class SpuCreateVO implements Serializable {

    /** 新建商品的 SPU ID */
    private Long spuId;
}
