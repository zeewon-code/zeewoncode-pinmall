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

    private final MerchantSeckillService seckillMerchantService;

    @GetMapping("/activities")
    public Result<List<SeckillActivityVO>> listActivities(
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.success(
                seckillMerchantService.listActivities(loginUser.getUserId()));
    }

    @PostMapping("/activities")
    public Result<Long> createActivity(
            @RequestBody @Valid SeckillActivityCreateDTO dto,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家创建秒杀活动: userId={}, title={}",
                loginUser.getUserId(), dto.getTitle());
        return Result.success(
                seckillMerchantService.createActivity(dto, loginUser.getUserId()));
    }

    @PutMapping("/activities/{id}")
    public Result<Void> updateActivity(
            @PathVariable Long id,
            @RequestBody @Valid SeckillActivityCreateDTO dto,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家编辑秒杀活动: userId={}, activityId={}", loginUser.getUserId(), id);
        seckillMerchantService.updateActivity(id, dto, loginUser.getUserId());
        return Result.success();
    }

    @PutMapping("/activities/{id}/status")
    public Result<Void> updateStatus(
            @PathVariable Long id,
            @RequestBody @Valid SeckillStatusDTO dto,
            @AuthenticationPrincipal LoginUser loginUser) {
        seckillMerchantService.updateStatus(id, dto.getStatus(), loginUser.getUserId());
        return Result.success();
    }

    @DeleteMapping("/activities/{id}")
    public Result<Void> deleteActivity(
            @PathVariable Long id,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家删除秒杀活动: userId={}, activityId={}", loginUser.getUserId(), id);
        seckillMerchantService.deleteActivity(id, loginUser.getUserId());
        return Result.success();
    }
}
