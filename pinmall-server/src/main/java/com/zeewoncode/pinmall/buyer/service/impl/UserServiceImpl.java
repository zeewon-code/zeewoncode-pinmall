package com.zeewoncode.pinmall.buyer.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.DeleteFlagConstant;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.dto.*;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.constant.StatusConstant;
import com.zeewoncode.pinmall.constant.UserTypeConstant;
import com.zeewoncode.pinmall.buyer.service.VerificationCodeService;
import com.zeewoncode.pinmall.support.BalanceService;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.BalanceLogVO;
import com.zeewoncode.pinmall.vo.LoginVO;
import com.zeewoncode.pinmall.vo.ResetTokenVO;
import com.zeewoncode.pinmall.vo.UserVO;
import com.zeewoncode.pinmall.entity.BalanceLog;
import com.zeewoncode.pinmall.entity.User;
import com.zeewoncode.pinmall.mapper.BalanceLogMapper;
import com.zeewoncode.pinmall.mapper.UserMapper;
import com.zeewoncode.pinmall.buyer.service.UserService;
import com.zeewoncode.pinmall.utils.JwtUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * C端-认证与用户模块
 */
@Service
public class UserServiceImpl implements UserService {

    /** 密码加密器 */
    @Autowired
    private PasswordEncoder passwordEncoder;
    /** 用户数据访问 */
    @Autowired
    private UserMapper userMapper;
    /** JWT 工具类 */
    @Autowired
    private JwtUtil jwtUtil;
    /** 验证码服务 */
    @Autowired
    private VerificationCodeService verificationCodeService;
    /** Redis 操作模板 */
    @Autowired
    private StringRedisTemplate redisTemplate;
    /** 用户余额服务 */
    @Autowired
    private BalanceService balanceService;
    /** 余额流水数据访问 */
    @Autowired
    private BalanceLogMapper balanceLogMapper;

    /** 重置密码令牌有效期 */
    private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(10);



    /**
     * 用户注册
     * @param registerDTO
     * @return
     */
    @Override
    public void register(RegisterDTO registerDTO) {
        // 2. 判断该用户是否已存在
        User userInDB = userMapper.selectByPhoneAndUser(registerDTO.getPhone());
        if (userInDB != null ) {
            throw new BaseException(ErrorCode.USER_ALREADY_EXIST);
        }
        if (!verificationCodeService.verify(registerDTO.getPhone(), registerDTO.getCode())) {
            throw new BaseException(ErrorCode.CODE_ERROR);
        }
        User user = new User();
        BeanUtils.copyProperties(registerDTO, user);

        // 3. 注册用户
        user.setPassword(passwordEncoder.encode(registerDTO.getPassword()));
        user.setStatus(StatusConstant.ENABLE);
        user.setUserType(UserTypeConstant.USER_TYPE_USER);
        user.setDeletedFlag(DeleteFlagConstant.NOT_DELETED);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        user.setAvatar(registerDTO.getAvatar());
        if (userMapper.insert(user) <= 0) {
            throw new BaseException(ErrorCode.USER_REGISTER_FAILED);
        }
    }

    /**
     * 用户登录
     * @param loginDTO
     * @return
     */
    @Override
    public LoginVO login(LoginDTO loginDTO) {
        User dbUser = userMapper.selectByPhoneAndUser(loginDTO.getPhone());
        if (dbUser == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        if (dbUser.getDeletedFlag() == DeleteFlagConstant.DELETED) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        if (dbUser.getStatus() == StatusConstant.DISABLE) {
            throw new BaseException(ErrorCode.USER_FROZEN);
        }
        // 校验密码
        boolean ok = passwordEncoder.matches(loginDTO.getPassword(), dbUser.getPassword());
        if (!ok) {
            throw new BaseException(ErrorCode.PASSWORD_ERROR);
        }

        String token = jwtUtil.generateToken(dbUser.getId(), dbUser.getUserType());
        return LoginVO.builder()
                .token(token)
                .userVO(BeanUtil.copyProperties(dbUser, UserVO.class))
                .build();
    }

    /**
     * 获取用户信息
     * @return
     */
    @Override
    public UserVO getById(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        return BeanUtil.copyProperties(user, UserVO.class);
    }

    /**
     * 修改个人信息
     * @param updateProfileDTO
     * @param userId
     * @return
     */
    @Override
    public void updateProfile(UpdateProfileDTO updateProfileDTO, Long userId) {
        User userDB = userMapper.selectById(userId);
        if (userDB == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        User user = new User();
        user.setId(userId);
        if (updateProfileDTO.getNickName() != null) {
            user.setNickname(updateProfileDTO.getNickName());
        }
        if (updateProfileDTO.getAvatar() != null) {
            user.setAvatar(updateProfileDTO.getAvatar());
        }
        user.setUpdatedAt(LocalDateTime.now());
        if (userMapper.updateById(user) <= 0) {
            throw new BaseException(ErrorCode.USER_UPDATE_FAILED);
        }
    }

    /**
     * 修改密码
     * @param changePasswordDTO
     * @param userId
     */
    @Override
    public void changePassword(ChangePasswordDTO changePasswordDTO, Long userId) {
        User userDB = userMapper.selectById(userId);
        if (userDB == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        String oldPassword = changePasswordDTO.getOldPassword();
        boolean ok = passwordEncoder.matches(oldPassword, userDB.getPassword());
        if (!ok) {
            throw new BaseException(ErrorCode.PASSWORD_ERROR);
        }
        String newPassword = changePasswordDTO.getNewPassword();
        User user = User.builder()
                .password(passwordEncoder.encode(newPassword))
                .id(userId)
                .updatedAt(LocalDateTime.now())
                .build();
        if (userMapper.updateById(user) <= 0) {
            throw new BaseException(ErrorCode.USER_PASSWORD_UPDATE_FAILED);
        }
    }

    /**
     * 获取重置密码验证码
     * @param phone
     * @return
     */
    @Override
    public String getResetCode(String phone) {
        // 查询用户是否存在
        User user = userMapper.selectByPhoneAndUser(phone);
        if (user == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        // 冻结的用户更改不了密码
        if (StatusConstant.DISABLE.equals(user.getStatus())) {
            throw new BaseException(ErrorCode.USER_FROZEN);
        }
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BaseException(ErrorCode.PHONE_ERROR);
        }
        return verificationCodeService.generate("reset", phone);
    }

    /**
     * 验证重置密码验证码
     * @param dto
     * @return
     */
    @Override
    public ResetTokenVO verifyResetCode(ResetVerifyDTO dto) {
        User user = userMapper.selectByPhoneAndUser(dto.getPhone());
        if (user == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        if (!verificationCodeService.verify("reset", dto.getPhone(), dto.getCode())) {
            throw new BaseException(ErrorCode.CODE_ERROR, "验证码错误或已失效");
        }
        String resetToken = UUID.randomUUID().toString().replace("-", "");
        String key = "auth:reset:token:" + resetToken;
        redisTemplate.opsForValue().set(
                "auth:reset:token:" + resetToken,
                user.getId().toString(),
                RESET_TOKEN_TTL
        );
        return ResetTokenVO.builder()
                .resetToken(resetToken)
                .expireIn((int) RESET_TOKEN_TTL.getSeconds())
                .build();
    }

    /**
     * 重置密码
     * @param dto
     */
    @Override
    @Transactional
    public void resetPassword(ResetPasswordDTO dto) {
        String userIdDb = redisTemplate.opsForValue().getAndDelete("auth:reset:token:" + dto.getResetToken());
        if (userIdDb == null) {
            throw new BaseException(ErrorCode.RESET_TOKEN_INVALID);
        }
        Long userId = Long.valueOf(userIdDb);
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        String encoded = passwordEncoder.encode(dto.getNewPassword());
        User newUser = User.builder().id(userId).password(encoded).build();
        if (userMapper.updateById(newUser) != 1) {
            throw new BaseException(ErrorCode.PASSWORD_RESET_FAILED);
        }
    }

    /**
     * 查询当前用户余额
     */
    @Override
    public BigDecimal getBalance(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BaseException(ErrorCode.USER_NOT_EXIST);
        }
        return user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
    }

    /**
     * 充值当前用户余额（学习项目：允许用户手动充值）
     */
    @Override
    @Transactional
    public BigDecimal rechargeBalance(BigDecimal amount, Long userId) {
        balanceService.add(userId, amount, BalanceService.TYPE_RECHARGE, null, null, "余额充值");
        return userMapper.selectBalanceById(userId);
    }

    /**
     * 查询当前用户余额流水
     */
    @Override
    public PageResult<BalanceLogVO> getBalanceLogs(Integer page, Integer size, Long userId) {
        PageHelper.startPage(page, size);
        List<BalanceLog> logs = balanceLogMapper.selectByUserId(userId);
        PageInfo<BalanceLog> pageInfo = new PageInfo<>(logs);
        List<BalanceLogVO> records = logs.stream().map(this::toBalanceLogVO).toList();
        return PageResult.of(pageInfo, records);
    }

    /**
     * 余额流水实体转换为 VO，并翻译流水类型文案
     *
     * @param log 余额流水实体
     * @return 余额流水 VO
     */
    private BalanceLogVO toBalanceLogVO(BalanceLog log) {
        return BalanceLogVO.builder()
                .id(log.getId())
                .type(log.getType())
                .typeText(balanceTypeText(log.getType()))
                .amount(log.getAmount())
                .balanceAfter(log.getBalanceAfter())
                .remark(log.getRemark())
                .createdAt(log.getCreatedAt())
                .build();
    }

    /**
     * 余额流水类型文案转换
     *
     * @param type 流水类型：1=余额充值，2=订单支付，3=售后退款，4=拼团退款
     * @return 类型文案，未知类型返回「未知」
     */
    private String balanceTypeText(Integer type) {
        if (type == null) return "未知";
        return switch (type) {
            case BalanceService.TYPE_RECHARGE -> "余额充值";
            case BalanceService.TYPE_PAY -> "订单支付";
            case BalanceService.TYPE_REFUND -> "售后退款";
            case BalanceService.TYPE_GROUPON_REFUND -> "拼团退款";
            default -> "未知";
        };
    }
}
