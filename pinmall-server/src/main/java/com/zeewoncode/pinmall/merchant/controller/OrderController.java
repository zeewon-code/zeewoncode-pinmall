package com.zeewoncode.pinmall.merchant.controller;


import com.zeewoncode.pinmall.dto.BatchShipDTO;
import com.zeewoncode.pinmall.dto.ShipDTO;
import com.zeewoncode.pinmall.entity.OrderCard;
import com.zeewoncode.pinmall.entity.OrderDetail;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.BatchShipVO;
import com.zeewoncode.pinmall.vo.ShipVO;
import com.zeewoncode.pinmall.vo.ShipmentVO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * B端-订单管理
 */
@RestController
@RequestMapping("/api/b/orders")
@Slf4j
public class OrderController {
    /** 商家订单业务 */
    @Autowired
    private com.zeewoncode.pinmall.merchant.service.OrderService  orderService;

    /**
     * 获取本店订单列表
     * @param status
     * @param page
     * @param size
     * @return
     */
    @GetMapping
    public Result<PageResult<OrderCard>> getOrderList(
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        log.info("获取本店订单列表:状态{}, 页码{}, 每页数量{}", status, page, size);
        return Result.success(orderService.getOrderList(status, page, size, loginUser.getUserId()));
    }

    /**
     * 获取本店订单详情
     * @param id 订单id
     * @return
     */
    @GetMapping("/{id}")
    public Result<OrderDetail> getOrderDetail(@PathVariable Long id,
                                              @AuthenticationPrincipal LoginUser loginUser) {
        log.info("获取本店订单详情: 订单id{}", id);
        return Result.success(orderService.getOrderDetail(id, loginUser.getUserId()));
    }

    /**
     * 订单发货
     * @param id
     * @param dto
     * @return
     */
    @PostMapping("/{id}/ship")
    public Result<ShipVO> ship(
            @PathVariable Long id,
            @RequestBody ShipDTO dto,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        log.info("订单发货: 订单id{}, 发货信息{}", id, dto);
        return Result.success(orderService.ship(id, dto, loginUser.getUserId()));
    }

    /**
     * 商家取消待发货订单并退款给买家
     * @param id 订单id
     * @return
     */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        log.info("商家取消订单: 订单id{}", id);
        orderService.cancelOrder(id, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 批量发货
     */
    @PostMapping("/batch-ship")
    public Result<BatchShipVO> batchShip(
            @Valid @RequestBody BatchShipDTO dto,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        log.info("批量发货: 共{}单", dto.getItems().size());
        return Result.success(orderService.batchShip(dto, loginUser.getUserId()));
    }

    /**
     * 查询本店订单物流轨迹
     */
    @GetMapping("/{id}/shipment")
    public Result<ShipmentVO> getShipment(
            @PathVariable Long id,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return Result.success(orderService.getShipment(id, loginUser.getUserId()));
    }


}
