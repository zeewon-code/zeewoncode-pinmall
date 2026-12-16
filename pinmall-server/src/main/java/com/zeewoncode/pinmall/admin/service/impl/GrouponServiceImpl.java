package com.zeewoncode.pinmall.admin.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.entity.GrouponDefine;
import com.zeewoncode.pinmall.entity.Spu;
import com.zeewoncode.pinmall.admin.service.GrouponService;
import com.zeewoncode.pinmall.mapper.GrouponMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import com.zeewoncode.pinmall.mapper.po.GrouponInstancesCount;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.utils.SafeCollectors;
import com.zeewoncode.pinmall.vo.GrouponAdminItemVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 平台拼团活动监控业务实现
 */
@Service
public class GrouponServiceImpl implements GrouponService {

    /** 商品数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 拼团数据访问 */
    @Autowired
    private GrouponMapper grouponMapper;

    /**
     * 获取拼团活动监控列表
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<GrouponAdminItemVO> listGroupon(Integer page, Integer size) {
        // 3.查询商品id
        List<Long> spuIds = spuMapper.selectIds(null, 1, null);
        if (CollectionUtils.isEmpty(spuIds)) {
            return PageResult.<GrouponAdminItemVO>builder()
                    .total(0).size(size).page(page).pages(0)
                    .records(Collections.emptyList()).build();
        }
        // 4.查询商品拼团信息
        PageHelper.startPage(page, size);
        List<GrouponDefine> grouponDefines = grouponMapper.selectGrouponDefinesBySpuIdAndStatus(spuIds, null);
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
                    .runningCount(countMap.get(grouponDefine.getId()).getRunningCount() != null
                            ? countMap.get(grouponDefine.getId()).getRunningCount() : 0)
                    .successCount(countMap.get(grouponDefine.getId()).getSuccessCount() != null
                            ? countMap.get(grouponDefine.getId()).getSuccessCount() : 0)
                    .failCount(countMap.get(grouponDefine.getId()).getFailCount() != null
                            ? countMap.get(grouponDefine.getId()).getFailCount() : 0)
                    .build();
            return grouponAdminItemVO;
        }).filter(Objects::nonNull).collect(Collectors.toList());
        return PageResult.of(pageInfo, vos);
    }

}
