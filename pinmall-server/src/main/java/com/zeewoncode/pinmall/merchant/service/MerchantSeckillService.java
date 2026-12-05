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

    void updateStatus(Long activityId, Integer status, Long userId);
}
