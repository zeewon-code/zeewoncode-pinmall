package com.zeewoncode.pinmall.admin.controller;

import com.zeewoncode.pinmall.admin.service.SeckillDashboardService;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.SeckillDashboardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A 端秒杀数据看板（只读）
 */
@RestController
@RequestMapping("/api/a/seckill")
@RequiredArgsConstructor
public class SeckillAdminController {

    private final SeckillDashboardService seckillDashboardService;

    @GetMapping("/dashboard")
    public Result<SeckillDashboardVO> dashboard() {
        return Result.success(seckillDashboardService.dashboard());
    }
}
