package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.dto.ShopApplyDTO;
import com.zeewoncode.pinmall.vo.ShopApplyVO;

public interface ShopApplyService {

    /**
     * 买家申请开店
     * @param shopApplyDTO
     * @param userId
     * @return
     */
    ShopApplyVO applyShop(ShopApplyDTO shopApplyDTO, Long userId);
}
