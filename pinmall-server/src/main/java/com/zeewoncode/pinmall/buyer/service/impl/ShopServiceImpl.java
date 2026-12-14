package com.zeewoncode.pinmall.buyer.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.buyer.service.ShopService;
import com.zeewoncode.pinmall.buyer.service.SpuService;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.dto.SpuListQueryDTO;
import com.zeewoncode.pinmall.entity.SpuCard;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.ShopVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * C端店铺浏览
 */
@Service
public class ShopServiceImpl implements ShopService {

    private static final int DEFAULT_PAGE_SIZE = 10;

    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private SpuService spuService;

    @Override
    public PageResult<ShopVO> searchShops(String keyword, Integer page, Integer size) {
        PageHelper.startPage(page == null ? 1 : page,
                size == null ? DEFAULT_PAGE_SIZE : size);
        List<ShopVO> shops = merchantMapper.selectVisibleShops(
                keyword == null ? null : keyword.trim());
        PageInfo<ShopVO> pageInfo = new PageInfo<>(shops);
        return shops.isEmpty()
                ? PageResult.empty(pageInfo)
                : PageResult.of(pageInfo, shops);
    }

    @Override
    public ShopVO getShopDetail(Long id) {
        ShopVO shop = id == null ? null : merchantMapper.selectVisibleShopById(id);
        if (shop == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST, "店铺不存在或已关闭");
        }
        return shop;
    }

    @Override
    public PageResult<SpuCard> getShopSpus(Long id, Integer page, Integer size, String sort) {
        // 冻结或已关闭的店铺直接拒绝，与商品列表的过滤条件保持一致
        getShopDetail(id);
        SpuListQueryDTO req = SpuListQueryDTO.builder()
                .merchantId(id)
                .sort(sort == null || sort.isBlank() ? "sales" : sort)
                .page(page == null ? 1 : page)
                .pageSize(size == null ? DEFAULT_PAGE_SIZE : size)
                .build();
        return spuService.getSpuList(req);
    }
}
