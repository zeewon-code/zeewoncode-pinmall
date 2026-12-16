package com.zeewoncode.pinmall.admin.controller;

import com.zeewoncode.pinmall.dto.MerchantAuditDTO;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.MerchantVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * A端-店铺管理
 */
@RestController
@RequestMapping("/api/a/merchant")
@Slf4j
public class MerchantController {

    /** 商家管理业务 */
    @Autowired
    private com.zeewoncode.pinmall.admin.service.MerchantService merchantService;

    /**
     * 店铺列表
     * @param auditStatus
     * @param keyword
     * @param page
     * @param size
     * @return
     */
    @GetMapping
    public Result<PageResult<MerchantVO>> merchantsList(
            @RequestParam(required = false) Integer auditStatus, // 0待审核 1已通过 2已拒绝
            @RequestParam(required = false) String keyword, // 店铺名模糊搜索
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size
    ) {
        log.info("店铺列表：auditStatus:{}, keyword:{}, page:{}, size:{}",
                auditStatus, keyword, page, size);
        return Result.success(merchantService.getMerchantsList(auditStatus, keyword, page, size));
    }

    /**
     * 店铺详情
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public Result<MerchantVO> merchantDetail(@PathVariable Long id) {
        log.info("店铺详情：id:{}", id);
        return Result.success(merchantService.getMerchantDetail(id));
    }

    /**
     * 审核通过开店申请
     */
    @PostMapping("/{id}/approve")
    public Result<String> approveMerchant(@PathVariable("id") Long merchantId) {
        log.info("审核通过开店申请：merchantId:{}", merchantId);
        merchantService.approveMerchant(merchantId);
        return Result.success("审核通过");
    }

    /**
     * 审核拒绝开店申请
     */
    @PostMapping("/{id}/reject")
    public Result<String> rejectMerchant(@PathVariable("id") Long merchantId,
                                         @RequestBody(required = false) MerchantAuditDTO dto) {
        log.info("审核拒绝开店申请：merchantId:{}", merchantId);
        merchantService.rejectMerchant(merchantId, dto == null ? null : dto.getRemark());
        return Result.success("已拒绝");
    }
}
