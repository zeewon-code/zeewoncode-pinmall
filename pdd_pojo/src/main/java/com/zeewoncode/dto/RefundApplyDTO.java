package com.zeewoncode.dto;

import com.zeewoncode.validation.InValues;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

@Data
public class RefundApplyDTO implements Serializable {

    @InValues(value = {1,2,3,4}, message = "类型不合法")
    private Integer reasonType;
    @Size(max = 255, message = "原因描述不能超过255个字符")
    private String reasonDesc;
}
