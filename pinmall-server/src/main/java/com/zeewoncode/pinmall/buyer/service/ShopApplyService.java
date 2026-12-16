package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.dto.ShopApplyDTO;
import com.zeewoncode.pinmall.vo.ShopApplyVO;

/**
 * 买家开店申请业务接口
 */
public interface ShopApplyService {

    /**
     * 买家申请开店
     * @param shopApplyDTO
     * @param userId
     * @return
     */
    ShopApplyVO applyShop(ShopApplyDTO shopApplyDTO, Long userId);

    /**
     * 查询当前用户的开店申请状态
     * @param userId
     * @return 未申请返回 null
     */
    ShopApplyVO getApplyStatus(Long userId);

    /**
     * 审核通过后，买家确认开店
     * @param userId
     * @return
     */
    ShopApplyVO activateShop(Long userId);
}
