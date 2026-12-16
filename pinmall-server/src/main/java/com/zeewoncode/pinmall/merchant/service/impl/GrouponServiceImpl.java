package com.zeewoncode.pinmall.merchant.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.dto.GrouponCreateDTO;
import com.zeewoncode.pinmall.dto.SpuStatusDTO;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.merchant.service.GrouponService;
import com.zeewoncode.pinmall.mapper.*;
import com.zeewoncode.pinmall.mapper.po.GrouponInstancesCount;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.task.GrouponExpireService;
import com.zeewoncode.pinmall.utils.SafeCollectors;
import com.zeewoncode.pinmall.vo.GrouponAdminItemVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 商家拼团管理业务实现
 */
@Service
public class GrouponServiceImpl implements GrouponService {

    /** 店铺数据访问 */
    @Autowired
    private MerchantMapper merchantMapper;
    /** 商品数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 拼团活动数据访问 */
    @Autowired
    private GrouponMapper grouponMapper;
    /** 商品规格数据访问 */
    @Autowired
    private SkuMapper skuMapper;
    /** 拼团失败善后服务 */
    @Autowired
    private GrouponExpireService grouponExpireService;

    /**
     * 店家获取店铺拼团列表
     * @param status
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<GrouponAdminItemVO> getGrouponsList(Integer status, Integer page, Integer size, Long userId) {
        // id,spuId,skuId,groupPrice,targetCount,status,startTime,endTime (groupon_define)
        // title (spu)
        // runningCount successCount failCount (groupon_instance)
        // 2.查询merchantId
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        Long merchantId = merchant.getId();
        // 3.查询店铺旗下的商品id
        List<Long> spuIds = spuMapper.selectIdByMerchantId(merchantId);
        if (CollectionUtils.isEmpty(spuIds)) {
            return PageResult.<GrouponAdminItemVO>builder()
                    .total(0).size(size).page(page).pages(0)
                    .records(Collections.emptyList()).build();
        }
        // 4.查询商品拼团信息
        PageHelper.startPage(page, size);
        List<GrouponDefine> grouponDefines = grouponMapper.selectGrouponDefinesBySpuIdAndStatus(spuIds, status);
        PageInfo<GrouponDefine> pageInfo = new PageInfo<>(grouponDefines);
        if (CollectionUtils.isEmpty(grouponDefines)) {
            return PageResult.empty(pageInfo);
        }
        // 查询title (spu)
        List<Long> spuIdList = SafeCollectors.distinctValues(grouponDefines, GrouponDefine::getSpuId);
        Map<Long, Spu> spuMap = spuIdList.isEmpty()
                ? Collections.emptyMap()
                : SafeCollectors.toMap(spuMapper.selectSpuByIds(spuIdList), Spu::getId);
        // runningCount successCount failCount (groupon_instance)
        List<Long> defineIds = SafeCollectors.distinctValues(grouponDefines, GrouponDefine::getId);
        List<GrouponInstancesCount> grouponInstancesCounts = defineIds.isEmpty()
                ? Collections.emptyList()
                : grouponMapper.selectDefineCountByDefineIds(defineIds);
        Map<Long, GrouponInstancesCount> countMap = new HashMap<>();
        if (!CollectionUtils.isEmpty(grouponInstancesCounts)) {
            countMap.putAll(SafeCollectors.toMap(grouponInstancesCounts, GrouponInstancesCount::getDefineId));
        }
        for (Long defineId : defineIds) {
            countMap.putIfAbsent(defineId, new GrouponInstancesCount(defineId, 0, 0, 0));
        }
        // 拼接GrouponAdminItemVO
        List<GrouponAdminItemVO> vos = grouponDefines.stream().map(grouponDefine -> {
            GrouponAdminItemVO grouponAdminItemVO = GrouponAdminItemVO.builder()
                    .id(grouponDefine.getId())
                    .spuId(grouponDefine.getSpuId())
                    .skuId(grouponDefine.getSkuId())
                    .groupPrice(grouponDefine.getGroupPrice().setScale(2, RoundingMode.HALF_UP))
                    .targetCount(grouponDefine.getTargetCount())
                    .status(grouponDefine.getStatus())
                    .startTime(grouponDefine.getStartTime())
                    .endTime(grouponDefine.getEndTime())
                    .title(spuMap.get(grouponDefine.getSpuId()).getTitle())
                    .runningCount(countMap.get(grouponDefine.getId()).getRunningCount() != null ? countMap.get(grouponDefine.getId()).getRunningCount() : 0)
                    .successCount(countMap.get(grouponDefine.getId()).getSuccessCount() != null ? countMap.get(grouponDefine.getId()).getSuccessCount() : 0)
                    .failCount(countMap.get(grouponDefine.getId()).getFailCount() != null ? countMap.get(grouponDefine.getId()).getFailCount() : 0)
                    .build();
            return grouponAdminItemVO;
        }).filter(Objects::nonNull).collect(Collectors.toList());
        return PageResult.of(pageInfo, vos);
    }

    /**
     * 创建拼团
     * @param grouponCreateDTO
     * @return
     */
    @Override
    public void createGroupon(GrouponCreateDTO grouponCreateDTO, Long userId) {
        // 校验参数
        Sku sku = skuMapper.selectSkuById(grouponCreateDTO.getSkuId());
        if (sku == null) {
            throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        }
        // 校验sku属于当前店铺
        Spu spuById = spuMapper.getSpuById(sku.getSpuId());
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (!spuById.getMerchantId().equals(merchant.getId())) {
            throw new BaseException(ErrorCode.SKU_INFO_ERROR);
        }
        // groupPrice 必须小于等于 sku本来的价格
        if ((grouponCreateDTO.getGroupPrice().compareTo(sku.getPrice())) > 0){
            throw new BaseException(ErrorCode.GROUPON_PRICE_ERROR);
        }
        // 校验startTime,endTime：允许立即开始（开始时间不晚于当前时间），结束时间需晚于当前时间且满足成团期限
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startTime = grouponCreateDTO.getStartTime();
        LocalDateTime endTime = grouponCreateDTO.getEndTime();
        Integer expireHours = grouponCreateDTO.getExpireHours();
        if (!(startTime.isBefore(endTime) && endTime.isAfter(now)
                && endTime.isAfter(startTime.plusHours(expireHours)))){
            throw new BaseException(ErrorCode.GROUPON_DEFINE_TIME_ERROR, "拼团活动时间错误或成团时间错误");
        }
        // 创建拼团活动
        GrouponDefine define = GrouponDefine.builder()
                .skuId(grouponCreateDTO.getSkuId())
                .spuId(sku.getSpuId())
                .groupPrice(grouponCreateDTO.getGroupPrice().setScale(2, RoundingMode.HALF_UP))
                .targetCount(grouponCreateDTO.getTargetCount())
                .expireHours(grouponCreateDTO.getExpireHours())
                .startTime(grouponCreateDTO.getStartTime())
                .endTime(grouponCreateDTO.getEndTime())
                .status(1)
                .createdAt(LocalDateTime.now())
                .build();
        if (grouponMapper.insertGrouponDefine(define) == 0) {
            throw new BaseException(ErrorCode.GROUPON_DEFINE_CREATE_FAILED);
        }
    }

    /**
     * 获取拼团活动详情
     * @param defineId
     * @return
     */
    @Override
    public GrouponAdminItemVO getGrouponDetail(Long defineId, Long userId) {
        // 2.校验该sku是否属于当前店铺
        GrouponDefine define = grouponMapper.selectGrouponDefineById(defineId);
        Spu spuById = spuMapper.getSpuById(define.getSpuId());
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (!spuById.getMerchantId().equals(merchant.getId())) {
            throw new BaseException(ErrorCode.SKU_INFO_ERROR);
        }
        // 3.查询拼团详情
        GrouponDefine grouponDefine = grouponMapper.selectGrouponDefineById(defineId);
        if (grouponDefine == null) {
            throw new BaseException(ErrorCode.GROUPON_DEFINE_NOT_EXIST);
        }
        // title, runningCount, successCount, failCount
        List<GrouponInstancesCount> grouponInstancesCounts = grouponMapper.selectDefineCountByDefineIds(List.of(defineId));
        // 活动下还没有任何团时，统计查询不会返回记录，这里给出全 0 的默认值
        GrouponInstancesCount grouponInstancesCount = grouponInstancesCounts.isEmpty()
                ? new GrouponInstancesCount(defineId, 0, 0, 0)
                : grouponInstancesCounts.get(0);
        GrouponAdminItemVO grouponAdminItemVO = GrouponAdminItemVO.builder()
                .id(grouponDefine.getId())
                .spuId(grouponDefine.getSpuId())
                .skuId(grouponDefine.getSkuId())
                .groupPrice(grouponDefine.getGroupPrice().setScale(2, RoundingMode.HALF_UP))
                .targetCount(grouponDefine.getTargetCount())
                .status(grouponDefine.getStatus())
                .startTime(grouponDefine.getStartTime())
                .endTime(grouponDefine.getEndTime())
                .title(spuById.getTitle())
                .runningCount(grouponInstancesCount.getRunningCount())
                .successCount(grouponInstancesCount.getSuccessCount())
                .failCount(grouponInstancesCount.getFailCount())
                .build();
        return grouponAdminItemVO;
    }

    /**
     * 启用 / 停用拼团活动
     * @param defineId
     * @param dto
     * @return
     */
    @Override
    @Transactional
    public void updateGrouponDefineStatus(Long defineId, SpuStatusDTO dto, Long userId) {
        // 2.校验该sku是否属于当前店铺
        GrouponDefine define = grouponMapper.selectGrouponDefineById(defineId);
        Spu spuById = spuMapper.getSpuById(define.getSpuId());
        Merchant merchant = merchantMapper.selectMerchantByUserId(userId);
        if (!spuById.getMerchantId().equals(merchant.getId())) {
            throw new BaseException(ErrorCode.SKU_INFO_ERROR);
        }
        // 3.查询拼团活动是否存在
        GrouponDefine grouponDefine = grouponMapper.selectGrouponDefineById(defineId);
        if (grouponDefine == null) {
            throw new BaseException(ErrorCode.GROUPON_DEFINE_NOT_EXIST);
        }
        if (grouponDefine.getStatus().equals(dto.getStatus())) {
            throw new BaseException(ErrorCode.GROUPON_DEFINE_STATUS_UPDATE_FAILED,
                    "当前拼团活动状态已为" + (dto.getStatus().equals(1) ? "启用" : "停用"));
        }
        // 4.更新拼团活动状态
        if (grouponMapper.updateGrouponDefineStatus(defineId, dto.getStatus()) == 0) {
            throw new BaseException(ErrorCode.GROUPON_DEFINE_STATUS_UPDATE_FAILED);
        }
        if (dto.getStatus().equals(0)) {
            // 停用后让进行中的团失败：复用拼团失败善后逻辑，统一处理订单取消、余额退款、库存回补、优惠券退回与通知
            List<GrouponInstance> instanceList =
                    grouponMapper.selectGrouponInstanceByDefineIdAndStatus(defineId, 0);
            for (GrouponInstance instance : instanceList) {
                grouponExpireService.failInstance(instance.getId());
            }
        }
    }

}
