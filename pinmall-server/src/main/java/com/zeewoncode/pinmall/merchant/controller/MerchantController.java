package com.zeewoncode.pinmall.merchant.controller;

import com.zeewoncode.pinmall.dto.ShopApplyDTO;
import com.zeewoncode.pinmall.dto.ShopUpdateDTO;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.MerchantDashboardVO;
import com.zeewoncode.pinmall.vo.MerchantVO;
import com.zeewoncode.pinmall.vo.ShopApplyVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

/**
 * B端-开店与店铺模块
 */
@RestController
@RequestMapping("/api/b/merchant")
@Slf4j
public class MerchantController {

    @Autowired
    private com.zeewoncode.pinmall.merchant.service.MerchantService merchantService;

    /**
     * 申请开店
     * @param shopApplyDTO
     * @return
     */
    @PostMapping("/apply")
    public Result<ShopApplyVO> applyShop(@RequestBody @Valid ShopApplyDTO shopApplyDTO,
                                         @AuthenticationPrincipal LoginUser loginUser) {
        log.info("申请开店:{}", shopApplyDTO);
        return Result.success(merchantService.applyShop(shopApplyDTO, loginUser.getUserId()));
    }

    /**
     * 获取我的店铺信息
     * @return
     */
    @GetMapping("/mine")
    public Result<MerchantVO> getMyShop(@AuthenticationPrincipal LoginUser loginUser) {
        log.info("获取我的店铺信息");
        return Result.success(merchantService.getMyShop(loginUser.getUserId()));
    }

    /**
     * 修改店铺信息
     * @param shopUpdateDTO
     * @return
     */
    @PutMapping("/mine")
    public Result<Void> updateShop(@RequestBody @Valid ShopUpdateDTO shopUpdateDTO,
                             @AuthenticationPrincipal LoginUser loginUser) {
        log.info("修改店铺信息:{}", shopUpdateDTO);
        merchantService.updateShop(shopUpdateDTO, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 修改店铺状态
     * @param status
     * @return
     */
    @PutMapping("/mine/status")
    public Result<Void> updateShopStatus(@RequestParam Integer status,
                                   @AuthenticationPrincipal LoginUser loginUser) {
        log.info("修改店铺状态:{}", status);
        merchantService.updateShopStatus(status, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 商家经营看板
     * @return
     */
    @GetMapping("/dashboard")
    public Result<MerchantDashboardVO> getMerchantDashboard(@AuthenticationPrincipal LoginUser loginUser) {
        log.info("获取商家经营看板数据");
        return Result.success(merchantService.getMerchantDashboard(loginUser.getUserId()));
    }
}
