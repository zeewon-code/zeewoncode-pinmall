package com.zeewoncode.pinmall.merchant.controller;

import com.zeewoncode.pinmall.dto.SeckillActivityCreateDTO;
import com.zeewoncode.pinmall.dto.SeckillStatusDTO;
import com.zeewoncode.pinmall.merchant.service.MerchantSeckillService;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.vo.SeckillActivityVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * B 端商家秒杀活动管理
 */
@Slf4j
@RestController
@RequestMapping("/api/b/seckill")
@RequiredArgsConstructor
public class MerchantSeckillController {

    /** 商家秒杀活动业务 */
    private final MerchantSeckillService seckillMerchantService;

    /**
     * 查询当前商家店铺下的秒杀活动列表。
     * 每个活动会附带其秒杀商品明细，并计算已售数量（总库存 - 剩余库存）；
     * 同时返回活动所处阶段（未开始/进行中/已结束/已停用）与服务端当前时间，便于前端倒计时。
     *
     * @param loginUser 当前登录商家用户，用于定位所属店铺
     * @return 秒杀活动视图列表
     */
    @GetMapping("/activities")
    public Result<List<SeckillActivityVO>> listActivities(
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.success(
                seckillMerchantService.listActivities(loginUser.getUserId()));
    }

    /**
     * 创建秒杀活动。
     * 要求结束时间晚于开始时间且晚于当前时间；活动下的秒杀商品必须属于当前商家，
     * 秒杀价需低于原价，秒杀库存会从普通 SKU 库存中划走（预留），互不超卖。
     *
     * @param dto       活动创建参数（标题、起止时间、秒杀商品列表等）
     * @param loginUser 当前登录商家用户
     * @return 新建活动的 ID
     */
    @PostMapping("/activities")
    public Result<Long> createActivity(
            @RequestBody @Valid SeckillActivityCreateDTO dto,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家创建秒杀活动: userId={}, title={}",
                loginUser.getUserId(), dto.getTitle());
        return Result.success(
                seckillMerchantService.createActivity(dto, loginUser.getUserId()));
    }

    /**
     * 编辑尚未开始的秒杀活动。
     * 活动一旦开始即不允许编辑；编辑时会先归还原活动占用的普通 SKU 库存，
     * 再按新参数重建秒杀商品并重新划走库存，最后在事务提交后刷新秒杀库存缓存。
     *
     * @param id        活动 ID
     * @param dto       活动编辑参数
     * @param loginUser 当前登录商家用户
     * @return 空结果，失败时抛出业务异常
     */
    @PutMapping("/activities/{id}")
    public Result<Void> updateActivity(
            @PathVariable Long id,
            @RequestBody @Valid SeckillActivityCreateDTO dto,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家编辑秒杀活动: userId={}, activityId={}", loginUser.getUserId(), id);
        seckillMerchantService.updateActivity(id, dto, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 启用或停用秒杀活动。
     * 状态只允许 0（停用）或 1（启用）：停用时把未售出的秒杀库存归还给普通 SKU，
     * 重新启用时再次从普通 SKU 划走剩余库存，并刷新秒杀库存缓存。
     *
     * @param id        活动 ID
     * @param dto       状态参数，status 取值 0 或 1
     * @param loginUser 当前登录商家用户
     * @return 空结果，失败时抛出业务异常
     */
    @PutMapping("/activities/{id}/status")
    public Result<Void> updateStatus(
            @PathVariable Long id,
            @RequestBody @Valid SeckillStatusDTO dto,
            @AuthenticationPrincipal LoginUser loginUser) {
        seckillMerchantService.updateStatus(id, dto.getStatus(), loginUser.getUserId());
        return Result.success();
    }

    /**
     * 删除秒杀活动（逻辑删除）。
     * 仅已停用的活动可以删除；删除前会兜底归还仍预留的普通 SKU 库存，
     * 秒杀商品记录保留，以便历史订单退款时仍能回补库存。
     *
     * @param id        活动 ID
     * @param loginUser 当前登录商家用户
     * @return 空结果，失败时抛出业务异常
     */
    @DeleteMapping("/activities/{id}")
    public Result<Void> deleteActivity(
            @PathVariable Long id,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家删除秒杀活动: userId={}, activityId={}", loginUser.getUserId(), id);
        seckillMerchantService.deleteActivity(id, loginUser.getUserId());
        return Result.success();
    }
}
