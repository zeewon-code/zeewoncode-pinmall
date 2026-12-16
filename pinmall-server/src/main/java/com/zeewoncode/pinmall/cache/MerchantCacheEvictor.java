package com.zeewoncode.pinmall.cache;

import com.zeewoncode.pinmall.mapper.SpuMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 商家变更后的缓存失效器：按商家维度批量清理商品详情与首页列表缓存
 */
@Component
public class MerchantCacheEvictor {

    /** 商品数据访问 */
    private final SpuMapper spuMapper;
    /** 缓存客户端 */
    private final CacheClient cacheClient;

    /**
     * 构造缓存失效器
     *
     * @param spuMapper   商品 Mapper，用于查询商家下的商品 ID
     * @param cacheClient 缓存客户端，执行缓存删除
     */
    public MerchantCacheEvictor(SpuMapper spuMapper, CacheClient cacheClient) {
        this.spuMapper = spuMapper;
        this.cacheClient = cacheClient;
    }

    /**
     * 店铺改名：只影响商品详情里的 shopName
     */
    public void evictShopInfo(Long merchantId) {
        evictDetails(merchantId);
    }

    /**
     * 冻结 / 解冻商家：
     * 影响首页列表是否展示，也影响详情是否可达
     */
    public void evictStatusChange(Long merchantId) {
        cacheClient.deleteAfterCommit(CacheKeys.HOME_SPU_LIST);
        evictDetails(merchantId);
    }

    /**
     * 清理该商家所有商品的详情缓存
     *
     * @param merchantId 商家 ID
     */
    private void evictDetails(Long merchantId) {
        List<Long> ids = spuMapper.selectIdsByMerchantId(merchantId);
        if (ids == null || ids.isEmpty()) {
            return;
        }
        String[] keys = ids.stream()
                .map(CacheKeys::spuDetail)
                .toArray(String[]::new);
        cacheClient.deleteAfterCommit(keys);
    }
}
