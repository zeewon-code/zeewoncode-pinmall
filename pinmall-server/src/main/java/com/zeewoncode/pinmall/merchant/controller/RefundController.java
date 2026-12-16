package com.zeewoncode.pinmall.merchant.controller;

import com.zeewoncode.pinmall.dto.RefundApproveDTO;
import com.zeewoncode.pinmall.dto.RefundRejectDTO;
import com.zeewoncode.pinmall.entity.RefundTrack;
import com.zeewoncode.pinmall.merchant.service.RefundService;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.RefundVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * B端-退款管理
 */
@RestController
@RequestMapping("/api/b/refunds")
@Slf4j
@Validated
public class RefundController {

    /** 商家退款业务 */
    @Autowired
    private RefundService refundService;

    /**
     * 商家退款列表
     * @param page
     * @param size
     * @param status
     * @return
     */
    @GetMapping
    public Result<PageResult<RefundVO>> listRefunds(@RequestParam(defaultValue = "1") Integer page,
                                                    @RequestParam(defaultValue = "10") @Max(value = 50, message = "每页数量不能超过50") Integer size,
                                                    @RequestParam(required = false) Integer status,
                                                    @AuthenticationPrincipal LoginUser loginUser) {
        log.info("分页查询退款列表: 页码{}, 每页数量{}, 状态{}", page, size, status);
        return Result.success(refundService.listRefunds(page, size, status, loginUser.getUserId()));
    }

    /**
     * 商家同意退款
     * @param refundId
     * @return
     */
    @PostMapping("/{refundId}/approve")
    public Result<String> approveRefund(@PathVariable Long refundId,
                                        @Valid @RequestBody(required = false) RefundApproveDTO dto,
                                        @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家同意退款: 退款单ID{}", refundId);
        refundService.approveRefund(refundId, dto, loginUser.getUserId());
        return Result.success("已同意退款");
    }

    /**
     * 商家确认收到退货
     */
    @PostMapping("/{refundId}/confirm-receipt")
    public Result<String> confirmReturnReceipt(@PathVariable Long refundId,
                                               @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家确认收到退货: 退款单ID{}", refundId);
        refundService.confirmReturnReceipt(refundId, loginUser.getUserId());
        return Result.success("已确认收货并退款");
    }

    /**
     * 商家拒绝退款
     * @param refundId
     * @param refundRejectDTO
     * @param loginUser
     * @return
     */
    @PostMapping("/{refundId}/reject")
    public Result<String> rejectRefund(@PathVariable Long refundId,
                                     @Valid @RequestBody RefundRejectDTO refundRejectDTO,
                                     @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家拒绝退款: 退款单ID{}, 拒绝原因{}", refundId, refundRejectDTO.getRejectReason());
        refundService.rejectRefund(refundId, refundRejectDTO.getRejectReason(), loginUser.getUserId());
        return Result.success("已拒绝退款");
    }

    /**
     * 商家查看退货物流轨迹
     */
    @GetMapping("/{refundId}/tracks")
    public Result<java.util.List<RefundTrack>> getRefundTracks(@PathVariable Long refundId,
                                                              @AuthenticationPrincipal LoginUser loginUser) {
        log.info("商家查看退货物流轨迹: 退款单ID{}", refundId);
        return Result.success(refundService.getRefundTracks(refundId, loginUser.getUserId()));
    }
}
