package com.zeewoncode.pinmall.buyer.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.buyer.service.SpuService;
import com.zeewoncode.pinmall.mapper.GrouponMapper;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.mapper.SkuMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import com.zeewoncode.pinmall.mapper.UserMapper;
import com.zeewoncode.pinmall.dto.SpuListQueryDTO;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.CategoryNodeVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.zeewoncode.pinmall.cache.CacheClient;
import com.zeewoncode.pinmall.cache.CacheKeys;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 *  C端-商品浏览模块
 */
@Service
public class SpuServiceImpl implements SpuService {

    /** 商品 SPU 数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 拼团数据访问 */
    @Autowired
    private GrouponMapper grouponMapper;
    /** 商品 SKU 数据访问 */
    @Autowired
    private SkuMapper skuMapper;
    /** 商家数据访问 */
    @Autowired
    private MerchantMapper merchantMapper;
    /** 用户数据访问 */
    @Autowired
    private UserMapper userMapper;
    /** 缓存客户端 */
    @Autowired
    private CacheClient cacheClient;

    /** 首页商品列表每页数量 */
    private static final int HOME_PAGE_SIZE = 8;

    /**
     * 获取商品分类树
     * @return
     */
    @Override
    public List<CategoryNodeVO> getCategoryTree() {
        return cacheClient.getWithMutex(
                CacheKeys.CATEGORY_TREE,
                new TypeReference<List<CategoryNodeVO>>() {},
                Duration.ofMinutes(10),
                this::loadCategoryTree);
    }

    /**
     * 从数据库加载商品分类树（缓存 loader，由 getCategoryTree 通过互斥锁调用）
     * <p>一次性查出全部分类并按 sort 升序，先转 VO 建立 id→节点映射，
     * 再按 parentId 挂载：parentId=0 为一级分类，其余挂到父节点下</p>
     *
     * @return 一级分类列表（children 内嵌套二级分类）
     */
    private List<CategoryNodeVO> loadCategoryTree() {
        // 1. 将所有的商品分类查询出来，按sort升序
        List<Category> categories  = spuMapper.selectListOrderByAsc();
        // 2. 转成VO，并建立map方便挂载
        Map<Long, CategoryNodeVO> NodeMap = new LinkedHashMap<>();
        List<CategoryNodeVO> root = new ArrayList<>();
        for (Category c : categories ) {
            CategoryNodeVO categoryNodeVO = new CategoryNodeVO();
            categoryNodeVO.setId(c.getId());
            categoryNodeVO.setName(c.getName());
            categoryNodeVO.setLevel(c.getLevel());
            categoryNodeVO.setChildren(new ArrayList<>());
            NodeMap.put(c.getId(), categoryNodeVO);
        }
        //3.按 parent_id 组装父子关系
        for (Category c : categories ) {
            CategoryNodeVO nodeVO = NodeMap.get(c.getId());
            if (c.getParentId() == 0L) {
                // 代表是一级分类
                root.add(nodeVO);
            } else {
                // 代表二级分类
                CategoryNodeVO parent = NodeMap.get(c.getParentId());
                if (parent != null) {
                    parent.getChildren().add(nodeVO);
                }
            }
        }
        return root;
    }


    /**
     * 获取商品列表
     * @param req
     * @return
     */
    @Override
    public PageResult<SpuCard> getSpuList(SpuListQueryDTO req) {
        if (req.getMinPrice() != null && req.getMaxPrice() != null
                && req.getMinPrice().compareTo(req.getMaxPrice()) > 0) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "最低价不能大于最高价");
        }
        if (req.getMinSales() != null && req.getMaxSales() != null
                && req.getMinSales() > req.getMaxSales()) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "最低销量不能大于最高销量");
        }

        boolean cacheable = isHomeFirstPage(req);

        // 非首页条件：不走缓存，直接查库
        if (!cacheable) {
            return loadSpuListFromDb(req);
        }

        // 首页第一页：互斥重建 + 缓存主体（不含拼团）
        PageResult<SpuCard> result = cacheClient.getWithMutex(
                CacheKeys.HOME_SPU_LIST,
                new TypeReference<PageResult<SpuCard>>() {},
                Duration.ofMinutes(5),
                () -> loadHomeSpuListForCache(req));

        // 无论缓存命中还是刚重建，都实时补拼团
        fillActiveGroupons(result.getRecords());
        return result;
    }

    /**
     * 普通查询：不再在方法内操作缓存
     */
    private PageResult<SpuCard> loadSpuListFromDb(SpuListQueryDTO req) {
        PageHelper.startPage(req.getPage(), req.getPageSize(), true);
        List<SpuCard> list = spuMapper.selectSpuList(req);
        PageInfo<SpuCard> pageInfo = new PageInfo<>(list);
        return list.isEmpty()
                ? PageResult.empty(pageInfo)
                : PageResult.of(pageInfo, list);
    }

    /**
     * 首页缓存 loader：返回不带拼团字段的副本
     * getWithMutex 会把返回值写入缓存
     */
    private PageResult<SpuCard> loadHomeSpuListForCache(SpuListQueryDTO req) {
        PageResult<SpuCard> result = loadSpuListFromDb(req);
        return new PageResult<>(
                result.getTotal(),
                result.getSize(),
                result.getPage(),
                result.getPages(),
                result.getRecords().stream()
                        .map(this::copyWithoutGroupon)
                        .toList());
    }

    /**
     * 只缓存首页默认第一页，避免关键词/分类/排序导致 key 泛滥
     */
    private boolean isHomeFirstPage(SpuListQueryDTO req) {
        return req != null
                && Integer.valueOf(1).equals(req.getPage())
                && Integer.valueOf(HOME_PAGE_SIZE).equals(req.getPageSize())
                && "sales".equals(req.getSort())
                && req.getCategoryId() == null
                && req.getMerchantId() == null
                && (req.getKeyword() == null || req.getKeyword().isBlank())
                && req.getMinPrice() == null
                && req.getMaxPrice() == null
                && req.getMinSales() == null
                && req.getMaxSales() == null;
    }

    /**
     * 缓存副本：去掉拼团字段，避免把过期拼团信息写进缓存
     */
    private SpuCard copyWithoutGroupon(SpuCard source) {
        SpuCard copy = new SpuCard();
        BeanUtils.copyProperties(source, copy);
        copy.setHasGroupon(false);
        copy.setGroupPrice(null);
        return copy;
    }

    /**
     * 用当前进行中的拼团数据覆盖卡片上的拼团字段
     */
    private void fillActiveGroupons(List<SpuCard> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        List<Long> spuIds = records.stream()
                .map(SpuCard::getId)
                .filter(Objects::nonNull)
                .toList();
        if (spuIds.isEmpty()) {
            return;
        }
        List<SpuCard> grouponCards = grouponMapper.selectActiveGrouponPriceBySpuIds(spuIds);
        Map<Long, SpuCard> grouponMap = grouponCards == null
                ? Collections.emptyMap()
                : grouponCards.stream().collect(Collectors.toMap(
                        SpuCard::getId, c -> c, (a, b) -> a));
        for (SpuCard card : records) {
            SpuCard groupon = grouponMap.get(card.getId());
            card.setHasGroupon(groupon != null);
            card.setGroupPrice(groupon != null ? groupon.getGroupPrice() : null);
        }
    }

    /**
     * 获取商品详情
     * @param id // 商品表spu的id
     * @return
     */
    @Override
    public SpuDetail getSpuDetail(Long id) {
        // 参数校验
        if (id == null || id <= 0) {
            throw new BaseException(ErrorCode.PARAM_ERROR);
        }
        String key = CacheKeys.spuDetail(id);
        // 判断是否是缓存了空值，否则 get 返回 null 无法区分"未命中"和"已缓存空值"
        if (cacheClient.isNullCached(key)) {
            throw new BaseException(ErrorCode.SPU_DETAIL_NOT_EXIST);
        }
        SpuDetail detail = cacheClient.getWithMutex(
                key,
                new TypeReference<SpuDetail>() {
                },
                Duration.ofMinutes(10),
                () -> loadSpuDetailFromDb(id, key));
        // 每次返回前刷新拼团，缓存中永远不保存拼团
        detail.setGroupons(grouponMapper.selectGrouponDefineListBySpuId(id));
        return detail;
    }

    // 从数据库加载商品详情
    private SpuDetail loadSpuDetailFromDb(Long id, String key) {
        // 不再读缓存：getWithMutex 已做首次读 + 双重检查
        List<Sku> skus = skuMapper.selectSkuListBySpuId(id);
        SpuDetail spuDetail = spuMapper.getSpuDetailById(id);
        if (spuDetail == null) {
            cacheClient.setNull(key, Duration.ofSeconds(60));
            throw new BaseException(ErrorCode.SPU_DETAIL_NOT_EXIST);
        }

        List<Spu> spus = spuMapper.selectSpuByIds(new ArrayList<>(List.of(id)));
        if (spus == null || spus.isEmpty()) {
            cacheClient.setNull(key, Duration.ofSeconds(60));
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        }

        Spu spu = spus.get(0);
        if (spu.getImages() != null) {
            spuDetail.setImages(Arrays.stream(spu.getImages().split(","))
                    .filter(item -> !item.isEmpty())
                    .collect(Collectors.toList()));
        }

        Merchant merchant = merchantMapper.selectMerchantById(spuDetail.getMerchantId());
        User merchantUser = merchant == null ? null : userMapper.selectById(merchant.getUserId());
        if (merchant == null
                || !Integer.valueOf(0).equals(merchant.getDeletedFlag())
                || merchantUser == null
                || !Integer.valueOf(1).equals(merchantUser.getStatus())) {
            throw new BaseException(ErrorCode.SPU_NOT_SALE);
        }

        spuDetail.setShopName(merchant.getShopName());
        spuDetail.setSkus(skus);
        spuDetail.setGroupons(null);

        // 不再手动 set 缓存，由 getWithMutex 统一写入
        return spuDetail;
    }
}
