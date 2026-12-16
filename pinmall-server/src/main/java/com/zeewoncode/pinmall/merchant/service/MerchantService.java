package com.zeewoncode.pinmall.merchant.service;

import com.zeewoncode.pinmall.dto.ShopUpdateDTO;
import com.zeewoncode.pinmall.vo.MerchantDashboardVO;
import com.zeewoncode.pinmall.vo.MerchantVO;

/**
 * 商家店铺管理业务接口
 */
public interface MerchantService {

    /**
     * 获取我的店铺信息
     * @param userId
     * @return
     */
    MerchantVO getMyShop(Long userId);

    /**
     * 修改店铺信息
     * @param shopUpdateDTO
     * @param userId
     */
    void updateShop(ShopUpdateDTO shopUpdateDTO, Long userId);

    /**
     * 商家经营看板
     * @param userId
     * @return
     */
    MerchantDashboardVO getMerchantDashboard(Long userId);

}
