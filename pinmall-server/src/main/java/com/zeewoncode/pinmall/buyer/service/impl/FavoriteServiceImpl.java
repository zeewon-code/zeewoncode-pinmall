package com.zeewoncode.pinmall.buyer.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.entity.Spu;
import com.zeewoncode.pinmall.entity.SpuCard;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.buyer.service.FavoriteService;
import com.zeewoncode.pinmall.mapper.FavoriteMapper;
import com.zeewoncode.pinmall.mapper.SkuMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import com.zeewoncode.pinmall.result.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class FavoriteServiceImpl implements FavoriteService {

    @Autowired
    private FavoriteMapper favoriteMapper;
    @Autowired
    private SpuMapper spuMapper;
    @Autowired
    private SkuMapper skuMapper;

    @Override
    public void addFavorite(Long spuId, Long userId) {
        Spu spu = spuMapper.getSpuById(spuId);
        if (spu == null || spu.getDeletedFlag() != 0) {
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        }
        favoriteMapper.insert(userId, spuId);
    }

    @Override
    public void removeFavorite(Long spuId, Long userId) {
        favoriteMapper.delete(userId, spuId);
    }

    @Override
    public boolean isFavorited(Long spuId, Long userId) {
        return favoriteMapper.count(userId, spuId) > 0;
    }

    @Override
    public PageResult<SpuCard> getFavorites(Integer page, Integer size, Long userId) {
        PageHelper.startPage(page, size);
        List<Long> spuIds = favoriteMapper.selectSpuIds(userId);
        PageInfo<Long> pageInfo = new PageInfo<>(spuIds);
        if (spuIds.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        List<Spu> spus = spuMapper.selectSpuByIds(spuIds);
        Map<Long, Spu> spuMap = spus == null
                ? Collections.emptyMap()
                : spus.stream().collect(Collectors.toMap(Spu::getId, s -> s, (a, b) -> a));
        List<SpuCard> priceCards = skuMapper.selectSkuMinPriceAndMaxPriceBySpuIds(spuIds);
        Map<Long, SpuCard> priceMap = priceCards == null
                ? Collections.emptyMap()
                : priceCards.stream().collect(Collectors.toMap(SpuCard::getId, c -> c, (a, b) -> a));

        List<SpuCard> records = spuIds.stream().map(spuId -> {
            Spu spu = spuMap.get(spuId);
            if (spu == null) {
                return null;
            }
            SpuCard card = new SpuCard();
            card.setId(spu.getId());
            card.setTitle(spu.getTitle());
            card.setMainImage(spu.getMainImage());
            card.setSales(spu.getSales());
            card.setStatus(spu.getStatus());
            SpuCard price = priceMap.get(spuId);
            if (price != null && price.getMinPrice() != null) {
                card.setMinPrice(price.getMinPrice().setScale(2, RoundingMode.HALF_UP));
                card.setMaxPrice(price.getMaxPrice().setScale(2, RoundingMode.HALF_UP));
            } else {
                card.setMinPrice(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                card.setMaxPrice(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            }
            return card;
        }).filter(Objects::nonNull).collect(Collectors.toList());
        return PageResult.of(pageInfo, records);
    }
}
