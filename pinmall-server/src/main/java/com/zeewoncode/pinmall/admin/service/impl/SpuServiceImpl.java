package com.zeewoncode.pinmall.admin.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.dto.SpuStatusDTO;
import com.zeewoncode.pinmall.entity.Spu;
import com.zeewoncode.pinmall.entity.SpuCard;
import com.zeewoncode.pinmall.admin.service.SpuService;
import com.zeewoncode.pinmall.cache.CacheKeys;
import com.zeewoncode.pinmall.mapper.GrouponMapper;
import com.zeewoncode.pinmall.mapper.SkuMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.utils.SafeCollectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.zeewoncode.pinmall.cache.CacheClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 平台商品监督业务实现
 */
@Service
public class SpuServiceImpl implements SpuService {

    /** 商品数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 商品规格数据访问 */
    @Autowired
    private SkuMapper skuMapper;
    /** 拼团数据访问 */
    @Autowired
    private GrouponMapper grouponMapper;
    /** 缓存客户端 */
    @Autowired
    private CacheClient cacheClient;

    /**
     * 获取商品监督列表
     * @param merchantId
     * @param status
     * @param categoryId
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<SpuCard> listAllSpuCards(Long merchantId, Integer status,
                                               Long categoryId, Integer page, Integer size) {
        // spu:id , title, mainImage, sales
        // sku:minPrice, maxPrice
        // groupon_define: groupPrice, hasGroupon=true(status=1)
        PageHelper.startPage(page, size);
        List<Long> spuIds = spuMapper.selectIds(merchantId, status, categoryId);
        PageInfo<Long> info = new PageInfo<>(spuIds);
        if (spuIds == null || spuIds.size() == 0) {
            return PageResult.empty(info);
        }
        // 通过spu表获取id, title, mainImage, sales
        List<Spu> spus = spuMapper.selectSpuByIds(spuIds);
        Map<Long, Spu> spuMap = SafeCollectors.toMap(spus, Spu::getId);
        // 通过spuIds在sku表获取minPrice, maxPrice
        List<SpuCard> skuPriceList = skuMapper.selectSkuMinPriceAndMaxPriceBySpuIds(spuIds);
        Map<Long, SpuCard> skuMap = SafeCollectors.toMap(skuPriceList, SpuCard::getId);
        // 通过spuIds在groupon_define表获取groupPrice, hasGroupon
        List<SpuCard> grouponCards = grouponMapper.selectPriceBySpuIds(spuIds);
        Map<Long, SpuCard> grouponMap = SafeCollectors.toMap(grouponCards, SpuCard::getId);
        List<SpuCard> spuCardsList = spuIds.stream().map(spuId -> {
            Spu spu = spuMap.get(spuId);
            if (spu == null) {
                return null;
            }
            SpuCard spuCard = new SpuCard();
            spuCard.setId(spu.getId());
            spuCard.setTitle(spu.getTitle());
            spuCard.setMainImage(spu.getMainImage());
            spuCard.setSales(spu.getSales());
            spuCard.setStatus(spu.getStatus());
            SpuCard defaultCard = new SpuCard(spuId, "", "", BigDecimal.ZERO, BigDecimal.ZERO, 0, 0, BigDecimal.ZERO, false);
            SpuCard skuCard = skuMap.getOrDefault(spuId, defaultCard);
            SpuCard grouponCard = grouponMap.getOrDefault(spuId, defaultCard);
            if (skuCard != null) {
                spuCard.setMinPrice(skuCard.getMinPrice().setScale(2, RoundingMode.HALF_UP));
                spuCard.setMaxPrice(skuCard.getMaxPrice().setScale(2, RoundingMode.HALF_UP));
            }
            if (grouponCard != null) {
                spuCard.setGroupPrice(grouponCard.getGroupPrice().setScale(2, RoundingMode.HALF_UP));
                spuCard.setHasGroupon(grouponCard.getHasGroupon());
            }
            return spuCard;
        }).collect(Collectors.toList());
        return PageResult.of(info, spuCardsList);
    }

    /**
     * 强制下架 / 恢复
     * @param spuId
     * @param dto
     * @return
     */
    @Override
    public void PlatformForceControl(Long spuId, SpuStatusDTO dto) {
        Spu spuById = spuMapper.getSpuById(spuId);
        if ( spuById == null || spuById.getDeletedFlag() != 0) {
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        }
        Spu spu = Spu.builder().id(spuId).status(dto.getStatus()).build();
        if (spuMapper.update(spu) == 0) {
            throw new BaseException(ErrorCode.SPU_UPDATE_FAILED);
        }
        cacheClient.deleteAfterCommit(CacheKeys.spuDetail(spuId),
                CacheKeys.HOME_SPU_LIST);
    }

}
