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

    /** 秒杀看板业务 */
    private final SeckillDashboardService seckillDashboardService;

    /**
     * 秒杀数据看板
     * <p>返回活动总数、进行中活动数、参与商家数、SKU 数、库存与成交量/成交额汇总</p>
     *
     * @return 秒杀看板统计数据
     */
    @GetMapping("/dashboard")
    public Result<SeckillDashboardVO> dashboard() {
        return Result.success(seckillDashboardService.dashboard());
    }
}
