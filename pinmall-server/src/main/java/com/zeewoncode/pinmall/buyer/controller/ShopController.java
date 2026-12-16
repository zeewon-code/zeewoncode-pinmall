package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.buyer.service.ShopService;
import com.zeewoncode.pinmall.entity.SpuCard;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.ShopVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * C端-店铺浏览
 */
@RestController
@RequestMapping("/api/shops")
@Slf4j
public class ShopController {

    /** 店铺浏览服务 */
    @Autowired
    private ShopService shopService;

    /**
     * 搜索店铺（仅返回未冻结且已开通的商家）
     */
    @GetMapping
    public Result<PageResult<ShopVO>> searchShops(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        log.info("搜索店铺: keyword={}, page={}, size={}", keyword, page, size);
        return Result.success(shopService.searchShops(keyword, page, size));
    }

    /**
     * 获取店铺详情
     */
    @GetMapping("/{id}")
    public Result<ShopVO> getShopDetail(@PathVariable Long id) {
        log.info("获取店铺详情: id={}", id);
        return Result.success(shopService.getShopDetail(id));
    }

    /**
     * 获取店铺在售商品列表
     */
    @GetMapping("/{id}/spus")
    public Result<PageResult<SpuCard>> getShopSpus(
            @PathVariable Long id,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "12") Integer size) {
        log.info("获取店铺商品: id={}, page={}, size={}", id, page, size);
        return Result.success(shopService.getShopSpus(id, page, size, sort));
    }
}
