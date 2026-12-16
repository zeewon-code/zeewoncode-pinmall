package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.dto.ShopApplyDTO;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.vo.ShopApplyVO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * C端-开店申请
 */
@RestController
@RequestMapping("/api")
@Slf4j
public class ShopApplyController {

    /** 开店申请服务 */
    @Autowired
    private com.zeewoncode.pinmall.buyer.service.ShopApplyService shopApplyService;

    /**
     * 买家申请开店
     * @param shopApplyDTO
     * @return
     */
    @PostMapping("/shop/apply")
    public Result<ShopApplyVO> applyShop(@RequestBody @Valid ShopApplyDTO shopApplyDTO,
                                         @AuthenticationPrincipal LoginUser loginUser) {
        log.info("申请开店:{}", shopApplyDTO);
        return Result.success(shopApplyService.applyShop(shopApplyDTO, loginUser.getUserId()));
    }

    /**
     * 查询我的开店申请状态
     */
    @GetMapping("/shop/apply/status")
    public Result<ShopApplyVO> getApplyStatus(@AuthenticationPrincipal LoginUser loginUser) {
        return Result.success(shopApplyService.getApplyStatus(loginUser.getUserId()));
    }

    /**
     * 审核通过后确认开店
     */
    @PostMapping("/shop/activate")
    public Result<ShopApplyVO> activateShop(@AuthenticationPrincipal LoginUser loginUser) {
        log.info("买家确认开店");
        return Result.success(shopApplyService.activateShop(loginUser.getUserId()));
    }
}
