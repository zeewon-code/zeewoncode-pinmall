package com.zeewoncode.pinmall.cache;

import com.zeewoncode.pinmall.mapper.SpuMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MerchantCacheEvictor {

    private final SpuMapper spuMapper;
    private final CacheClient cacheClient;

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
     * 关店 / 恢复营业 / 冻结商家：
     * 影响首页列表是否展示，也影响详情是否可达
     */
    public void evictStatusChange(Long merchantId) {
        cacheClient.deleteAfterCommit(CacheKeys.HOME_SPU_LIST);
        evictDetails(merchantId);
    }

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
