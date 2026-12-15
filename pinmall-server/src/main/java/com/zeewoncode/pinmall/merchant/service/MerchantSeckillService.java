package com.zeewoncode.pinmall.merchant.service;

import com.zeewoncode.pinmall.dto.SeckillActivityCreateDTO;
import com.zeewoncode.pinmall.vo.SeckillActivityVO;

import java.util.List;

/**
 * 商家端秒杀活动管理
 */
public interface MerchantSeckillService {

    List<SeckillActivityVO> listActivities(Long userId);

    Long createActivity(SeckillActivityCreateDTO dto, Long userId);

    /**
     * 编辑已发布且尚未开始的秒杀活动
     * @param activityId 活动id
     * @param dto 活动信息
     * @param userId 当前商家用户id
     */
    void updateActivity(Long activityId, SeckillActivityCreateDTO dto, Long userId);

    void updateStatus(Long activityId, Integer status, Long userId);

    /**
     * 删除已停用且无成交订单的秒杀活动
     */
    void deleteActivity(Long activityId, Long userId);
}
