package com.zeewoncode.pinmall.dto;

import com.zeewoncode.pinmall.validation.InValues;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;



import java.io.Serializable;

/**
 * 通用状态修改请求参数（如用户启用/冻结）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StatusDTO implements Serializable {


    @InValues(value = {1, 0}, message = "值必须是1或0")
    private Integer status; // 1正常 0冻结
}
