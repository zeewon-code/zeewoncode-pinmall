package com.zeewoncode.pinmall.entity;

import com.zeewoncode.pinmall.vo.CartItemVO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CartGroup implements Serializable {

    private Long merchantId;
    private String shopName;
    private List<CartItemVO> items;
}
