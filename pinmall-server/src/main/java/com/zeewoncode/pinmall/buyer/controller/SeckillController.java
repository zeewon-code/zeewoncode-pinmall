package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.buyer.service.SeckillService;
import com.zeewoncode.pinmall.dto.SeckillRequestDTO;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.vo.SeckillActivityVO;
import com.zeewoncode.pinmall.vo.SeckillResultVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * C 端秒杀接口
 */
@Slf4j
@RestController
@RequestMapping("/api/seckill")
@RequiredArgsConstructor
public class SeckillController {

    private final SeckillService seckillService;

    @GetMapping("/activities")
    public Result<List<SeckillActivityVO>> activities() {
        return Result.success(seckillService.listActivities());
    }

    @GetMapping("/activities/{id}")
    public Result<SeckillActivityVO> activity(@PathVariable Long id) {
        return Result.success(seckillService.getActivity(id));
    }

    @PostMapping("/orders")
    public Result<SeckillResultVO> seckill(
            @RequestBody @Valid SeckillRequestDTO dto,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("秒杀请求: userId={}, seckillSkuId={}, requestId={}",
                loginUser.getUserId(), dto.getSeckillSkuId(), dto.getRequestId());
        return Result.success(seckillService.seckill(dto, loginUser.getUserId()));
    }

    @GetMapping("/orders/result/{requestId}")
    public Result<SeckillResultVO> result(
            @PathVariable String requestId,
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.success(
                seckillService.getResult(requestId, loginUser.getUserId()));
    }
}
