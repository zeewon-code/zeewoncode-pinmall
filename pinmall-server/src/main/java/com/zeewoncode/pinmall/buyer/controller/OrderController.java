package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.dto.RefundApplyDTO;
import com.zeewoncode.pinmall.dto.RefundReturnShipDTO;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.dto.OrderCreateDTO;
import com.zeewoncode.pinmall.dto.OrderPayBatchDTO;
import com.zeewoncode.pinmall.dto.OrderPreviewDTO;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 买家订单接口
 */
@RestController
@RequestMapping("/api/orders")
@Slf4j
@Validated
public class OrderController {

    /** 订单服务 */
    @Autowired
    private com.zeewoncode.pinmall.buyer.service.OrderService orderService;

    /**
     * 提交订单
     * @param req
     * @return
     */
    @PostMapping
    public Result<OrderCreateBatchVO> createOrder(@RequestBody @Valid OrderCreateDTO req,
                                                  @AuthenticationPrincipal LoginUser loginUser) {
        log.info("提交订单:{}", req);
        return Result.success(orderService.createOrder(req, loginUser.getUserId()));
    }


    /**
     * 订单结算预览
     * @param orderPreviewDTO
     * @return
     */
    @PostMapping("/preview")
    public Result<OrderPreviewVO> previewOrder(@RequestBody @Valid OrderPreviewDTO orderPreviewDTO) {
        log.info("订单结算预览:{}", orderPreviewDTO);
        return Result.success(orderService.previewOrder(orderPreviewDTO));
    }

    /**
     * 取消待付款订单
     * @param id
     * @return
     */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancelOrderPendingPayMent(@PathVariable Long id,
                                            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("取消待付款订单:{}", id);
        orderService.cancelOrderPendingPayMent(id, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 获取订单支付倒计时
     * @param id
     * @return
     */
    @GetMapping("/{id}/countdown")
    public Result<CountdownVO> getCountdown(@PathVariable Long id) {
        log.info("获取订单支付倒计时:订单id：{}", id);
        return Result.success(orderService.getCountdown(id));
    }

    /**
     * 订单支付
     * @param id
     * @return
     */
    @PostMapping("/{id}/pay")
    public Result<PayVO> orderPay(@PathVariable Long id,
                                  @AuthenticationPrincipal LoginUser loginUser) {
        log.info("订单支付:{}", id);
        return Result.success(orderService.orderPay(id, loginUser.getUserId()));
    }

    /**
     * 批量支付订单（按店铺拆单后一次收银台支付）
     * @param req
     * @param loginUser
     * @return
     */
    @PostMapping("/pay-batch")
    public Result<PayBatchVO> orderPayBatch(@RequestBody @Valid OrderPayBatchDTO req,
                                            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("批量支付订单:{}", req.getOrderIds());
        return Result.success(orderService.payBatch(req.getOrderIds(), loginUser.getUserId()));
    }

    /**
     * 获取订单列表
     * @param status
     * @param page
     * @param size
     * @return
     */
    @GetMapping()
    public Result<PageResult<OrderCard>> getOrderList(@RequestParam(required = false) Integer status,
                                              @RequestParam(defaultValue = "1") Integer page,
                                              @RequestParam(defaultValue = "10") Integer size,
                                              @AuthenticationPrincipal LoginUser loginUser
    ) {
        log.info("获取订单列表:状态{}, 页码{}, 每页数量{}", status, page, size);
        return Result.success(orderService.getOrderList(status, page, size, loginUser.getUserId()));
    }

    /**
     * 获取订单详情
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public Result<OrderDetail> getOrderDetail(@PathVariable Long id,
                                              @AuthenticationPrincipal LoginUser loginUser) {
        log.info("获取订单详情:{}", id);
        return Result.success(orderService.getOrderDetail(id, loginUser.getUserId()));
    }

    /**
     * 查询订单物流与轨迹
     * @param orderId
     * @param loginUser
     * @return
     */
    @GetMapping("/{orderId}/shipment")
    public Result<ShipmentVO> getShipment(@PathVariable Long orderId,
                                          @AuthenticationPrincipal LoginUser loginUser) {
        log.info("查询订单物流与轨迹:订单id：{}", orderId);
        return Result.success(orderService.getShipment(orderId, loginUser.getUserId()));
    }

    /**
     * 确认收货
     * @param orderId
     * @param loginUser
     * @return
     */
    @PostMapping("/{orderId}/receive")
    public Result<Void> receiveOrder(@PathVariable Long orderId,
                                      @AuthenticationPrincipal LoginUser loginUser) {
        log.info("确认收货:{}", orderId);
        orderService.receiveOrder(orderId, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 申请退款
     * @param orderId
     * @param refundApplyDTO
     * @param loginUser
     * @return
     */
    @PostMapping("/{orderId}/refunds")
    public Result<RefundVO> applyRefund(@PathVariable Long orderId,
                                        @Valid @RequestBody RefundApplyDTO refundApplyDTO,
                                        @AuthenticationPrincipal LoginUser loginUser) {
        log.info("申请退款:订单id：{}, 退款原因：{}", orderId, refundApplyDTO);
        return Result.success(orderService.applyRefund(orderId, refundApplyDTO, loginUser.getUserId()));
    }

    /**
     * 查询订单退款单
     * @param orderId
     * @param loginUser
     * @return
     */
    @GetMapping("/{orderId}/refunds")
    public Result<PageResult<RefundVO>> getRefunds(@PathVariable Long orderId,
                                      @AuthenticationPrincipal LoginUser loginUser) {
        log.info("查询订单退款单:订单id：{}", orderId);
        return Result.success(orderService.getRefunds(orderId, loginUser.getUserId()));
    }

    /**
     * 获取我的退款列表
     * @param page
     * @param size
     * @param status
     * @return
     */
    @GetMapping("/refunds")
    public Result<PageResult<RefundVO>> getRefundList(@RequestParam(defaultValue = "1")  Integer page,
                                                      @RequestParam(defaultValue = "10") @Max(value = 50) Integer size,
                                                      @RequestParam(required = false) Integer status,
                                                      @AuthenticationPrincipal LoginUser loginUser){
        log.info("获取我的退款列表:状态{}, 页码{}, 每页数量{}", status, page, size);
        return Result.success(orderService.getMyRefundList(page, size, status, loginUser.getUserId()));
    }

    /**
     * 取消退款申请
     * @param refundId
     * @param loginUser
     * @return
     */
    @PostMapping("refunds/{refundId}/cancel")
    public Result<String> cancelRefundApply(@PathVariable Long refundId,
                                           @AuthenticationPrincipal LoginUser loginUser) {
        log.info("取消退款申请:{}", refundId);
        orderService.cancelRefundApply(refundId, loginUser.getUserId());
        return Result.success("取消成功");
    }

    /**
     * 买家填写退货物流
     */
    @PostMapping("refunds/{refundId}/return-shipment")
    public Result<String> submitReturnShipment(@PathVariable Long refundId,
                                               @Valid @RequestBody RefundReturnShipDTO dto,
                                               @AuthenticationPrincipal LoginUser loginUser) {
        log.info("填写退货物流: 退款单{}", refundId);
        orderService.submitReturnShipment(refundId, dto, loginUser.getUserId());
        return Result.success("退货物流已提交");
    }

    /**
     * 买家查看退货物流轨迹
     */
    @GetMapping("refunds/{refundId}/tracks")
    public Result<List<RefundTrack>> getRefundTracks(@PathVariable Long refundId,
                                                     @AuthenticationPrincipal LoginUser loginUser) {
        log.info("查看退货物流轨迹: 退款单{}", refundId);
        return Result.success(orderService.getRefundTracks(refundId, loginUser.getUserId()));
    }
}
