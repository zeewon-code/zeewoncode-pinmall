package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.dto.*;
import com.zeewoncode.pinmall.buyer.service.VerificationCodeService;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.vo.LoginVO;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.BalanceLogVO;
import com.zeewoncode.pinmall.vo.ResetTokenVO;
import com.zeewoncode.pinmall.vo.UserVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/**
 * C端-认证与用户模块
 */
@RestController
@RequestMapping("/api/")
@Slf4j
@Validated
public class UserController {

    /** 用户服务 */
    @Autowired
    private com.zeewoncode.pinmall.buyer.service.UserService userService;
    /** 验证码服务 */
    @Autowired
    private VerificationCodeService verificationCodeService;

    /**
     * 用户注册
     */
    @PostMapping("auth/register")
    public Result<Void> register(@RequestBody @Valid RegisterDTO registerDTO) {
        log.info("用户注册: phone={}", maskPhone(registerDTO.getPhone()));
        userService.register(registerDTO);
        return Result.success();
    }

    /**
     * 获取注册验证码
     * @param phone
     * @return
     */
    @PostMapping("auth/code")
    public Result<String> getRegisterCode(
            @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
            @NotBlank(message = "手机号不能为空")
            @RequestParam String phone) {
        log.info("获取注册验证码: phone={}", maskPhone(phone));
        return Result.success(verificationCodeService.generate(phone));

    }

    /**
     * 用户登录
     * @param loginDTO
     * @return
     */
    @PostMapping("auth/login")
    public Result<LoginVO> login(@RequestBody @Valid LoginDTO loginDTO) {
        log.info("用户登录: phone={}", maskPhone(loginDTO.getPhone()));
        return Result.success(userService.login(loginDTO));
    }

    /**
     * 获取当前用户信息
     */
    @GetMapping("users/me")
    public Result<UserVO> getUserInfo(@AuthenticationPrincipal LoginUser loginUser) {
        Long userId = loginUser.getUserId();
        log.info("获取当前用户信息: {}", userId);
        return Result.success(userService.getById(userId));
    }

    /**
     * 修改个人信息
     * @param updateProfileDTO
     * @return
     */
    @PutMapping("users/me")
    public Result<Void> updateProfile(@RequestBody @Valid UpdateProfileDTO updateProfileDTO,
                                @AuthenticationPrincipal LoginUser loginUser) {
        Long userId = loginUser.getUserId();
        log.info("修改个人信息: {},{}", updateProfileDTO, userId);
        userService.updateProfile(updateProfileDTO, userId);
        return Result.success();
    }

    /**
     * 查询当前用户余额
     */
    @GetMapping("users/me/balance")
    public Result<BigDecimal> getBalance(@AuthenticationPrincipal LoginUser loginUser) {
        Long userId = loginUser.getUserId();
        log.info("查询用户余额: {}", userId);
        return Result.success(userService.getBalance(userId));
    }

    /**
     * 充值当前用户余额（学习项目：允许用户手动充值）
     */
    @PostMapping("users/me/balance/recharge")
    public Result<BigDecimal> rechargeBalance(@RequestBody @Valid BalanceRechargeDTO balanceRechargeDTO,
                                              @AuthenticationPrincipal LoginUser loginUser) {
        Long userId = loginUser.getUserId();
        log.info("用户余额充值: {}, 充值金额: {}", userId, balanceRechargeDTO.getAmount());
        return Result.success(userService.rechargeBalance(balanceRechargeDTO.getAmount(), userId));
    }

    /**
     * 查询当前用户余额流水
     */
    @GetMapping("users/me/balance/logs")
    public Result<PageResult<BalanceLogVO>> getBalanceLogs(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") @Max(value = 50, message = "每页数量不能超过50") Integer size,
            @AuthenticationPrincipal LoginUser loginUser) {
        Long userId = loginUser.getUserId();
        log.info("查询用户余额流水: {}", userId);
        return Result.success(userService.getBalanceLogs(page, size, userId));
    }

    /**
     * 修改密码
     * @param changePasswordDTO
     * @return
     */
    @PutMapping("users/me/password")
    public Result<Void> changePassword(@RequestBody @Valid ChangePasswordDTO changePasswordDTO,
                                 @AuthenticationPrincipal LoginUser loginUser) {
        Long userId = loginUser.getUserId();
        log.info("修改密码: userId={}", userId);
        userService.changePassword(changePasswordDTO, userId);
        return Result.success();
    }

    /**
     * 获取重置密码验证码
     * @param phone
     * @return
     */
    @PostMapping("auth/password/code")
    public Result<String> getResetCode(@Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
                                       @NotBlank(message = "手机号不能为空")
                                       @RequestParam String phone) {
        log.info("获取重置密码验证码: phone={}", maskPhone(phone));
        return Result.success(userService.getResetCode(phone));
    }

    /**
     * 验证重置密码验证码
     * @param dto
     * @return
     */
    @PostMapping("/auth/password/verify")
    public Result<ResetTokenVO> verifyResetCode(@Valid @RequestBody ResetVerifyDTO dto) {
        log.info("验证重置密码验证码: phone = {}", maskPhone(dto.getPhone()));
        return Result.success(userService.verifyResetCode(dto));
    }

    /**
     * 重置密码
     * @param dto
     * @return
     */
    @PostMapping("/auth/password/reset")
    public Result<Void> resetPassword(@Valid @RequestBody ResetPasswordDTO dto) {
        log.info("提交重置密码请求");
        userService.resetPassword(dto);
        return Result.success();
    }

    /**
     * 手机号脱敏，用于日志打印
     * <p>非 11 位手机号原样返回</p>
     *
     * @param phone 原始手机号
     * @return 形如 138****8888 的脱敏手机号
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.length() != 11) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }
}
