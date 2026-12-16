package com.zeewoncode.pinmall.admin.controller;

import com.zeewoncode.pinmall.entity.OrderCard;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.RefundVO;
import jakarta.validation.constraints.Max;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * A端-订单监管
 */
@RestController
@RequestMapping("/api/a/orders")
@Slf4j
public class OrderController {

    /** 订单管理业务 */
    @Autowired
    private com.zeewoncode.pinmall.admin.service.OrderService orderService;

    /**
     * 全平台订单查询
     * @param merchantId
     * @param status
     * @param startTime
     * @param endTime
     * @param page
     * @param size
     * @return
     */
    @GetMapping
    public Result<PageResult<OrderCard>> selectOrders(
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) LocalDateTime startTime,
            @RequestParam(required = false) LocalDateTime endTime,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size
    ) {
        log.info("全平台订单查询: merchantId={}, status={}, startTime={}, endTime={}, page={}, Size={}",
                merchantId, status, startTime, endTime, page, size);
        return Result.success(orderService.selectOrders(merchantId, status, startTime, endTime, page, size));
    }

    /**
     * 全平台退款查询
     * @param page
     * @param size
     * @param status
     * @return
     */
    @GetMapping("/refunds")
    public Result<PageResult<RefundVO>> selectRefunds(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") @Max(value = 50, message = "页大小不能超过50") Integer size,
            @RequestParam(required = false) Integer status
    ) {
        log.info("全平台退款查询: status={}, page={}, Size={}", status, page, size);
        return Result.success(orderService.selectRefunds(status, page, size));
    }
}
