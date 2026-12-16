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

    /** 默认每页数量 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 商家数据访问 */
    @Autowired
    private MerchantMapper merchantMapper;
    /** 商品浏览服务 */
    @Autowired
    private SpuService spuService;

    /**
     * 分页搜索店铺列表
     * <p>只返回可见店铺（未删除且正常营业），keyword 为空时不过滤，非空时按店铺名模糊匹配；
     * 页码与每页数量为空时使用默认值（1 / 10）</p>
     *
     * @param keyword 店铺名关键词，可为空
     * @param page    页码，可为空
     * @param size    每页数量，可为空
     * @return 店铺分页结果
     */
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

    /**
     * 查询店铺详情
     * <p>仅能查询可见店铺，ID 为空、店铺不存在或已关闭时统一抛出 MERCHANT_NOT_EXIST</p>
     *
     * @param id 店铺（商家）ID
     * @return 店铺详情
     */
    @Override
    public ShopVO getShopDetail(Long id) {
        ShopVO shop = id == null ? null : merchantMapper.selectVisibleShopById(id);
        if (shop == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST, "店铺不存在或已关闭");
        }
        return shop;
    }

    /**
     * 分页查询指定店铺下的商品列表
     * <p>先校验店铺可见性（冻结或关闭的店铺直接拒绝），再复用商品列表查询并按商家过滤；
     * sort 为空时默认按销量排序</p>
     *
     * @param id    店铺（商家）ID
     * @param page  页码，可为空
     * @param size  每页数量，可为空
     * @param sort  排序方式，可为空
     * @return 店铺商品分页结果
     */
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
