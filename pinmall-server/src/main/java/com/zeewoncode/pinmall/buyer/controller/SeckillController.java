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

    /** 秒杀服务 */
    private final SeckillService seckillService;

    /**
     * 查询可参与的秒杀活动列表（只返回可见活动，店铺关闭的活动会被过滤）
     *
     * @return 秒杀活动列表
     */
    @GetMapping("/activities")
    public Result<List<SeckillActivityVO>> activities() {
        return Result.success(seckillService.listActivities());
    }

    /**
     * 查询秒杀活动详情（含活动下各秒杀 SKU 的实时库存）
     *
     * @param id 秒杀活动 ID
     * @return 秒杀活动详情
     */
    @GetMapping("/activities/{id}")
    public Result<SeckillActivityVO> activity(@PathVariable Long id) {
        return Result.success(seckillService.getActivity(id));
    }

    /**
     * 提交秒杀下单请求（异步，返回排队结果，最终结果需轮询查询接口）
     *
     * @param dto       秒杀请求参数，含秒杀 SKU ID 与幂等请求号
     * @param loginUser 当前登录用户
     * @return 秒杀排队结果
     */
    @PostMapping("/orders")
    public Result<SeckillResultVO> seckill(
            @RequestBody @Valid SeckillRequestDTO dto,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("秒杀请求: userId={}, seckillSkuId={}, requestId={}",
                loginUser.getUserId(), dto.getSeckillSkuId(), dto.getRequestId());
        return Result.success(seckillService.seckill(dto, loginUser.getUserId()));
    }

    /**
     * 查询秒杀下单结果（只能查询自己发起的请求）
     *
     * @param requestId 秒杀请求号
     * @param loginUser 当前登录用户
     * @return 秒杀结果，含排队/成功/失败状态
     */
    @GetMapping("/orders/result/{requestId}")
    public Result<SeckillResultVO> result(
            @PathVariable String requestId,
            @AuthenticationPrincipal LoginUser loginUser) {
        return Result.success(
                seckillService.getResult(requestId, loginUser.getUserId()));
    }
}
