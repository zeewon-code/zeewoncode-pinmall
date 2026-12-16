package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.entity.SpuCard;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * C端-商品收藏
 */
@RestController
@RequestMapping("/api/favorites")
@Slf4j
public class FavoriteController {

    /** 商品收藏服务 */
    @Autowired
    private com.zeewoncode.pinmall.buyer.service.FavoriteService favoriteService;

    /**
     * 收藏商品
     */
    @PostMapping("/{spuId}")
    public Result<Void> addFavorite(@PathVariable Long spuId,
                                    @AuthenticationPrincipal LoginUser loginUser) {
        log.info("收藏商品: spuId={}", spuId);
        favoriteService.addFavorite(spuId, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 取消收藏
     */
    @DeleteMapping("/{spuId}")
    public Result<Void> removeFavorite(@PathVariable Long spuId,
                                       @AuthenticationPrincipal LoginUser loginUser) {
        log.info("取消收藏: spuId={}", spuId);
        favoriteService.removeFavorite(spuId, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 收藏状态
     */
    @GetMapping("/{spuId}/status")
    public Result<Boolean> getFavoriteStatus(@PathVariable Long spuId,
                                             @AuthenticationPrincipal LoginUser loginUser) {
        return Result.success(favoriteService.isFavorited(spuId, loginUser.getUserId()));
    }

    /**
     * 我的收藏列表
     */
    @GetMapping
    public Result<PageResult<SpuCard>> listFavorites(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("我的收藏列表: page={}, size={}", page, size);
        return Result.success(favoriteService.getFavorites(page, size, loginUser.getUserId()));
    }
}
