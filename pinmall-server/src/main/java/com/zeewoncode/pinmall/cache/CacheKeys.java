package com.zeewoncode.pinmall.cache;

/**
 * C 端热点数据缓存 Key
 */
public final class CacheKeys {

    /** 缓存 key 统一前缀 */
    private static final String CACHE_PREFIX = "pinmall:cache:";
    /** 缓存互斥锁 key 统一前缀 */
    private static final String LOCK_PREFIX = "pinmall:lock:";

    /** 分类树 */
    public static final String CATEGORY_TREE = CACHE_PREFIX + "category:tree";

    /** 首页商品列表第一页 */
    public static final String HOME_SPU_LIST = CACHE_PREFIX + "spu:list:home";

    /** 商品详情前缀 */
    public static final String SPU_DETAIL_PREFIX = CACHE_PREFIX + "spu:detail:";

    /** 用户鉴权信息 */
    public static String userAuth(Long userId) {
        return CACHE_PREFIX + "user:auth:" + userId;
    }

    /**
     * 商品详情缓存 key
     *
     * @param spuId 商品 SPU 主键
     * @return 完整缓存 key
     */
    public static String spuDetail(Long spuId) {
        return SPU_DETAIL_PREFIX + spuId;
    }

    /**
     * 根据缓存 key 生成对应的互斥锁 key
     * pinmall:cache:spu:detail:2 -> pinmall:lock:spu:detail:2
     */
    public static String lockOf(String cacheKey) {
        if (cacheKey == null || cacheKey.isBlank()) {
            throw new IllegalArgumentException("cacheKey must not be blank");
        }
        String suffix = cacheKey.startsWith(CACHE_PREFIX)
                ? cacheKey.substring(CACHE_PREFIX.length())
                : cacheKey;
        return LOCK_PREFIX + suffix;
    }
}