package com.zeewoncode.pinmall.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResetPasswordDTO implements Serializable {

    @NotBlank(message = "Reset token cannot be blank")
    private String resetToken;
    @NotBlank(message = "新密码不能为空")
    @Pattern(regexp = "^\\S+$", message = "密码不能包含任何空白字符")
    private String newPassword;
}
