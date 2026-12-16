package com.zeewoncode.pinmall.admin.controller;

import com.zeewoncode.pinmall.admin.service.DashboardService;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.AdminDashboardVO;
import com.zeewoncode.pinmall.vo.RefundDashboardVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A端-平台看板
 */
@RestController
@RequestMapping("/api/a/dashboard")
@Slf4j
public class DashboardController {
    /** 平台看板业务 */
    @Autowired
    private DashboardService dashboardService;

    /**
     * 获取平台看板数据
     * @return
     */
    @GetMapping
    public Result<AdminDashboardVO> getDashboardData() {
        log.info("获取平台看板数据");
        return Result.success(dashboardService.getDashboardData());
    }

    /**
     * 退货退款运营看板
     */
    @GetMapping("/refunds")
    public Result<RefundDashboardVO> getRefundDashboardData() {
        log.info("获取退货退款运营看板数据");
        return Result.success(dashboardService.getRefundDashboardData());
    }
}
