package com.zeewoncode.pinmall.merchant.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.dto.*;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.merchant.service.SpuService;
import com.zeewoncode.pinmall.mapper.*;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.utils.InfoValidator;
import com.zeewoncode.pinmall.utils.SafeCollectors;
import com.zeewoncode.pinmall.vo.SpuCreateVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.zeewoncode.pinmall.cache.CacheClient;
import com.zeewoncode.pinmall.cache.CacheKeys;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;


/**
 * 商家商品管理业务实现
 */
@Service
public class SpuServiceImpl implements SpuService {

    /** 店铺数据访问 */
    @Autowired
    private MerchantMapper merchantMapper;
    /** 商品数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 商品规格数据访问 */
    @Autowired
    private SkuMapper skuMapper;
    /** 拼团活动数据访问 */
    @Autowired
    private GrouponMapper grouponMapper;
    /** 商品类目数据访问 */
    @Autowired
    private CategoryMapper categoryMapper;
    /** 缓存客户端 */
    @Autowired
    private CacheClient cacheClient;

    /**
     * 我的商品列表
     * @param pageNum
     * @param pageSize
     * @param keyword
     * @param categoryId
     * @param status
     * @return
     */
    @Override
    public PageResult<SpuCard> listSpuCards(Integer pageNum, Integer pageSize,
                                            String keyword, Long categoryId,
                                            Integer status, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (merchant == null) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        Long merchantId = merchant.getId();
        PageHelper.startPage(pageNum, pageSize);
        List<Spu> spuList = spuMapper.selectSpuByMerchantId(merchantId, keyword, categoryId, status);
        PageInfo<Spu> info = new PageInfo<>(spuList);
        if (spuList == null || spuList.size() == 0) {
            return PageResult.empty(info);
        }
        // 批量查表sku,groupon_define
        // 差minPrice,maxPrice,groupPrice,hasGroupon字段
        // sku
        List<Long> spuIds = SafeCollectors.distinctValues(spuList, Spu::getId);
        List<SpuCard> skuList = skuMapper.selectSkuMinPriceAndMaxPriceBySpuIds(spuIds);
        Map<Long, SpuCard> skuMap = SafeCollectors.toMap(skuList, SpuCard::getId);
        // groupon_define
        List<GrouponDefine> grouponDefineList = grouponMapper.selectGrouponDefineListBySpuIds(spuIds);
        Map<Long, GrouponDefine> grouponDefineMap = SafeCollectors.toMap(grouponDefineList, GrouponDefine::getSpuId);
        List<SpuCard> spuCardList = spuList.stream().map(spu -> {
            Long spuId = spu.getId();
            SpuCard spuCard = new SpuCard();
            spuCard.setId(spuId);
            spuCard.setTitle(spu.getTitle());
            spuCard.setMainImage(spu.getMainImage());
            spuCard.setSales(spu.getSales());
            spuCard.setStatus(spu.getStatus());
            SpuCard skuAgg = skuMap.get(spuId);
            if (skuAgg != null) {
                spuCard.setMinPrice(skuAgg.getMinPrice() != null
                        ? skuAgg.getMinPrice().setScale(2, RoundingMode.HALF_UP) : null);
                spuCard.setMaxPrice(skuAgg.getMaxPrice() != null
                        ? skuAgg.getMaxPrice().setScale(2, RoundingMode.HALF_UP) : null);
            }
            GrouponDefine define = grouponDefineMap.get(spuId);
            spuCard.setGroupPrice(define != null ? define.getGroupPrice().setScale(2, RoundingMode.HALF_UP) : null);
            spuCard.setHasGroupon(define != null);
            return spuCard;
        }).filter(Objects::nonNull).collect(Collectors.toList());
        return PageResult.of(info, spuCardList);
    }

    /**
     * 新建商品
     * @param dto
     * @return
     */
    @Override
    @Transactional
    public SpuCreateVO addSpu(SpuCreateDTO dto, Long userId) {
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        // 对信息进行校验
        InfoValidator.validateName(dto.getTitle());
        if (dto.getSubtitle() != null) InfoValidator.validateName(dto.getSubtitle());
        if (dto.getMainImage() != null) InfoValidator.validateAvatarUrl(dto.getMainImage());
        if (dto.getImages() != null) InfoValidator.validateAvatarUrlList(dto.getImages());
        if (categoryMapper.selectCategoryById(dto.getCategoryId()) == null)
            throw new BaseException(ErrorCode.CATEGORY_NOT_EXIST);
        // 涉及到的数据表，spu,sku
        List<String> images = dto.getImages();
        Integer freeShipping = dto.getFreeShipping() == null ? 1 : dto.getFreeShipping();
        BigDecimal shippingFee = normalizeShippingFee(freeShipping, dto.getShippingFee());
        Spu spu = Spu.builder()
                .title(dto.getTitle())
                .subtitle(dto.getSubtitle())
                .mainImage(dto.getMainImage())
                .images(images != null ? String.join(",", images) : null)
                .merchantId(merchant.getId())
                .categoryId(dto.getCategoryId())
                .details(dto.getDetails())
                .freeShipping(freeShipping)
                .shippingFee(shippingFee)
                .status(0)
                .deletedFlag(0)
                .build();
        if (spuMapper.insert(spu) != 1)
            throw new BaseException(ErrorCode.SPU_ADD_FAILED);
        List<Sku> skuList = new ArrayList<>();
        for (SkuDTO skuDTO : dto.getSkus()) {
            Sku sku = new Sku();
            BeanUtils.copyProperties(skuDTO, sku);
            sku.setSpuId(spu.getId());
            sku.setLockedStock(0);
            sku.setStatus(0);
            skuList.add(sku);
        }
        // 收集所有出现过的非空字段
        Set<String> activeFields = new LinkedHashSet<>();
        for (Sku sku : skuList) {
            if (sku.getSpuId() != null) activeFields.add("spu_id");
            if (sku.getSpecs() != null && !sku.getSpecs().isEmpty()) activeFields.add("specs");
            if (sku.getPrice() != null) activeFields.add("price");
            if (sku.getStock() != null) activeFields.add("stock");
            if (sku.getImage() != null && !sku.getImage().isEmpty()) activeFields.add("image");
        }
        if (skuMapper.insertBatch(skuList, new ArrayList<>(activeFields)) == 0) {
            throw new BaseException(ErrorCode.SKU_ADD_FAILED);
        }

        cacheClient.deleteAfterCommit(CacheKeys.HOME_SPU_LIST);
        return SpuCreateVO.builder().spuId(spu.getId()).build();
    }

    /**
     * 获取商品详情
     * @param id
     * @return
     */
    @Override
    public SpuDetail getSpuDetail(Long id, Long userId) {
       // 校验当前商品是否属于当前店铺
        if (!haveSpuOperation(userId, id)) {
            throw new BaseException(ErrorCode.CURRENT_USER_NOT_PERMISSION);
        }
        SpuDetail spuDetail = spuMapper.getSpuDetailById(id);
        if (spuDetail == null)
            throw new BaseException(ErrorCode.SPU_DETAIL_NOT_EXIST);
        List<Spu> spus = spuMapper.selectSpuByIds(new ArrayList<>(List.of(id)));
        if (spus == null || spus.isEmpty())
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        String images = spus.get(0).getImages();
        if (images != null) {
            List<String> imagesList = Arrays.stream(images.split(","))
                    .filter(item -> !item.isEmpty())
                    .collect(Collectors.toList());
            spuDetail.setImages(imagesList);
        }
        spuDetail.setShopName(merchantMapper.selectMerchantById(spuDetail.getMerchantId()).getShopName());
        List<Sku> skus = skuMapper.selectSkuListBySpuId(id);
        if (skus == null)
            throw new BaseException(ErrorCode.SKU_NOT_EXIST);
        List<GrouponDefine> defines = grouponMapper.selectGrouponDefineListBySpuId(id);
        SpuDetail detailVO = new SpuDetail();
        BeanUtils.copyProperties(spuDetail, detailVO);
        detailVO.setSkus(skus);
        detailVO.setGroupons(defines);
        return detailVO;
    }

    /**
     * 编辑商品
     * @param id
     * @param dto
     */
    @Override
    public void editSpu(Long id, SpuEditDTO dto, Long userId) {
        if (!haveSpuOperation(userId, id)) {
            throw new BaseException(ErrorCode.CURRENT_USER_NOT_PERMISSION);
        }
        if (dto.getCategoryId() != null && categoryMapper.selectCategoryById(dto.getCategoryId()) == null)
            throw new BaseException(ErrorCode.CATEGORY_NOT_EXIST);
        if (dto.getTitle() != null) InfoValidator.validateName(dto.getTitle());
        if (dto.getSubtitle() != null) InfoValidator.validateName(dto.getSubtitle());
        if (dto.getMainImage() != null) InfoValidator.validateAvatarUrl(dto.getMainImage());
        String images = null;
        if (dto.getImages() != null && dto.getImages().size() > 0) {
            InfoValidator.validateAvatarUrlList(dto.getImages());
            images = String.join(",", dto.getImages());
        }
        Spu spu = new Spu();
        BeanUtils.copyProperties(dto, spu);
        if (dto.getFreeShipping() != null) {
            spu.setShippingFee(normalizeShippingFee(dto.getFreeShipping(), dto.getShippingFee()));
        }
        spu.setImages(images);
        spu.setId(id);
        if (spuMapper.update(spu) == 0) {
            throw new BaseException(ErrorCode.SPU_UPDATE_FAILED);
        }

        cacheClient.deleteAfterCommit(CacheKeys.spuDetail(id), CacheKeys.HOME_SPU_LIST);
    }

    /**
     * 软删除商品
     * @param id
     */
    @Override
    @Transactional
    public void softDeleteSpu(Long id, Long userId) {
        if (!haveSpuOperation(userId, id)) {
            throw new BaseException(ErrorCode.CURRENT_USER_NOT_PERMISSION);
        }
        Spu spuById = spuMapper.getSpuById(id);
        // 判断该商品是否已下架再进行删除
        if (spuById.getStatus() == 1) {
            throw new BaseException(ErrorCode.SPU_DELETE_FAILED, "该商品还在上架中，请先下架之后，再进行删除");
        }
        int result = spuMapper.softDeleteSpu(id);
        int resultSku = skuMapper.softDeleteSku(id);
        if (result == 0 || resultSku == 0) {
            throw new BaseException(ErrorCode.SPU_DELETE_FAILED);
        }

        cacheClient.deleteAfterCommit(CacheKeys.spuDetail(id), CacheKeys.HOME_SPU_LIST);
    }

    /**
     * 上架/下架商品
     * @param id
     * @param dto
     */
    @Override
    public void listAndDelist(Long id, SpuStatusDTO dto, Long userId) {
        // 校验当前商品是否属于当前店铺
        if (!haveSpuOperation(userId, id)) {
            throw new BaseException(ErrorCode.CURRENT_USER_NOT_PERMISSION);
        }
        Spu spu = spuMapper.getSpuById(id);
        if (spu.getStatus().equals(dto.getStatus())) throw new BaseException(ErrorCode.SPU_SAME_STATUS_ALREADY);
        if (spuMapper.listAndDelist(id, dto.getStatus()) == (0)) throw new BaseException(ErrorCode.SPU_UPDATE_FAILED);

        cacheClient.deleteAfterCommit(CacheKeys.spuDetail(id), CacheKeys.HOME_SPU_LIST);
    }

    /**
     * 归一化运费：包邮统一为 0；不包邮时必须设置大于 0 的固定运费
     */
    private BigDecimal normalizeShippingFee(Integer freeShipping, BigDecimal shippingFee) {
        if (Integer.valueOf(1).equals(freeShipping)) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (shippingFee == null || shippingFee.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "不包邮时请设置大于 0 的运费");
        }
        return shippingFee.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 判断当前用户是否有资格去进行对商品进行操作
     * @param userId
     * @param spuId
     * @return
     */
    public Boolean haveSpuOperation(Long userId, Long spuId) {
        // 查当前用户所在的店铺
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        // 查出该商品信息
        Spu spu = spuMapper.getSpuById(spuId);
        if (merchant == null || spu == null || spu.getDeletedFlag() == 1) {
            throw new BaseException(ErrorCode.SPU_NOT_EXIST, "商品不存在或店铺信息不存在");
        }
        // 商品信息的店铺id 得跟当前用户的店铺对应
        if (!merchant.getId().equals(spu.getMerchantId())) {
            return false;
        }
        return true;
    }

}
