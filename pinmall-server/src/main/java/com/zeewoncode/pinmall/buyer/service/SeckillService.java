package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.dto.SeckillRequestDTO;
import com.zeewoncode.pinmall.vo.SeckillActivityVO;
import com.zeewoncode.pinmall.vo.SeckillResultVO;

import java.util.List;

public interface SeckillService {

    List<SeckillActivityVO> listActivities();

    SeckillActivityVO getActivity(Long activityId);

    SeckillResultVO seckill(SeckillRequestDTO dto, Long userId);

    SeckillResultVO getResult(String requestId, Long userId);
}
