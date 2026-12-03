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

    @Autowired
    private SpuMapper spuMapper;
    @Autowired
    private GrouponMapper grouponMapper;
    @Autowired
    private SkuMapper skuMapper;
    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private CacheClient cacheClient;

    private static final int HOME_PAGE_SIZE = 8;

    /**
     * 获取商品分类树
     * @return
     */
    @Override
    public List<CategoryNodeVO> getCategoryTree() {
        List<CategoryNodeVO> cached = cacheClient.get(
                CacheKeys.CATEGORY_TREE,
                new TypeReference<List<CategoryNodeVO>>() {});
        if (cached != null) {
            return cached;
        }
        List<CategoryNodeVO> root = loadCategoryTree();
        cacheClient.set(CacheKeys.CATEGORY_TREE, root,
                cacheClient.jitter(Duration.ofMinutes(10)));
        return root;
    }

    private List<CategoryNodeVO> loadCategoryTree() {
        // 1. 将所有的商品分类查询出来，按sort升序
        List<Category> List = spuMapper.selectListOrderByAsc();
        // 2. 转成VO，并建立map方便挂载
        Map<Long, CategoryNodeVO> NodeMap = new LinkedHashMap<>();
        List<CategoryNodeVO> root = new ArrayList<>();
        for (Category c : List) {
            CategoryNodeVO categoryNodeVO = new CategoryNodeVO();
            categoryNodeVO.setId(c.getId());
            categoryNodeVO.setName(c.getName());
            categoryNodeVO.setLevel(c.getLevel());
            categoryNodeVO.setChildren(new ArrayList<>());
            NodeMap.put(c.getId(), categoryNodeVO);
        }
        //3.按 parent_id 组装父子关系
        for (Category c : List) {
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

        if (cacheable) {
            PageResult<SpuCard> cached = cacheClient.get(
                    CacheKeys.HOME_SPU_LIST,
                    new TypeReference<PageResult<SpuCard>>() {});
            if (cached != null) {
                // 缓存主体不含拼团字段，命中后实时补全
                fillActiveGroupons(cached.getRecords());
                return cached;
            }
        }
        // 注意：startPage 必须在缓存未命中后再调用，避免 PageHelper 的 ThreadLocal 残留
        PageHelper.startPage(req.getPage(), req.getPageSize(), true);
        List<SpuCard> list = spuMapper.selectSpuList(req);
        PageInfo<SpuCard> pageInfo = new PageInfo<>(list);

        PageResult<SpuCard> result = list.isEmpty()
                ? PageResult.empty(pageInfo)
                : PageResult.of(pageInfo, list);

        if (cacheable) {
            // 缓存里只放不带拼团字段的副本，拼团展示每次实时查询
            PageResult<SpuCard> cachePayload = new PageResult<>(
                    result.getTotal(),
                    result.getSize(),
                    result.getPage(),
                    result.getPages(),
                    result.getRecords().stream()
                            .map(this::copyWithoutGroupon)
                            .toList());
            cacheClient.set(CacheKeys.HOME_SPU_LIST, cachePayload,
                    cacheClient.jitter(Duration.ofMinutes(5)));
        }
        return result;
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
        SpuDetail cached = cacheClient.get(
                CacheKeys.spuDetail(id),
                new TypeReference<SpuDetail>() {});
        if (cached != null) {
            // 缓存主体不含拼团，命中后实时查询当前进行中的活动
            cached.setGroupons(grouponMapper.selectGrouponDefineListBySpuId(id));
            return cached;
        }

        // a. 根据spuid查询sku商品规格，封装成skus集合
        List<Sku> skus = skuMapper.selectSkuListBySpuId(id);
        // b. 根据spuid查询当前进行中的拼团活动
        List<GrouponDefine> groupons = grouponMapper.selectGrouponDefineListBySpuId(id);
        SpuDetail spuDetail = spuMapper.getSpuDetailById(id);
        if (spuDetail == null) {
            throw new BaseException(ErrorCode.SPU_DETAIL_NOT_EXIST);
        }
        List<Spu> spus = spuMapper.selectSpuByIds(new ArrayList<>(List.of(id)));
        if (spus == null || spus.isEmpty()) {
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        }
        Spu spu = spus.get(0);
        String images = spu.getImages();
        if (images != null) {
            List<String> list = Arrays.stream(images.split(","))
                    .filter(item -> !item.isEmpty())
                    .collect(Collectors.toList());
            spuDetail.setImages(list);
        }
        Merchant merchant = merchantMapper.selectMerchantById(spuDetail.getMerchantId());
        if (merchant == null
                || !Integer.valueOf(1).equals(merchant.getStatus())
                || !Integer.valueOf(0).equals(merchant.getDeletedFlag())) {
            throw new BaseException(ErrorCode.SPU_NOT_SALE);
        }
        spuDetail.setShopName(merchant.getShopName());
        spuDetail.setSkus(skus);

        // 写入缓存前清空拼团，避免活动时间边界滞后
        spuDetail.setGroupons(null);
        cacheClient.set(CacheKeys.spuDetail(id), spuDetail,
                cacheClient.jitter(Duration.ofMinutes(10)));

        // 当前请求返回实时拼团数据
        spuDetail.setGroupons(groupons);
        return spuDetail;
    }
}
