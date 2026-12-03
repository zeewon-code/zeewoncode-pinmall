package com.zeewoncode.pinmall.cache;

/**
 * C 端热点数据缓存 Key
 */
public final class CacheKeys {

    private CacheKeys() {
    }

    /** 分类树 */
    public static final String CATEGORY_TREE = "pinmall:cache:category:tree";

    /** 首页商品列表第一页 */
    public static final String HOME_SPU_LIST = "pinmall:cache:spu:list:home";

    /** 商品详情前缀 */
    public static final String SPU_DETAIL_PREFIX = "pinmall:cache:spu:detail:";

    /** 商品详情 */
    public static String spuDetail(Long spuId) {
        return SPU_DETAIL_PREFIX + spuId;
    }
}