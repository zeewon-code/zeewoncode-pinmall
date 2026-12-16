package com.zeewoncode.pinmall.admin.service;

import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.MerchantVO;

/**
 * 平台店铺管理业务接口
 */
public interface MerchantService {

    /**
     * 获取店铺列表
     * @param auditStatus
     * @param keyword
     * @param page
     * @param size
     * @return
     */
    PageResult<MerchantVO> getMerchantsList(Integer auditStatus,
                                            String keyword, Integer page, Integer size);

    /**
     * 获取店铺详情
     * @param id
     * @return
     */
    MerchantVO getMerchantDetail(Long id);

    void approveMerchant(Long merchantId);

    /**
     * 审核拒绝开店申请
     * @param merchantId
     * @param remark
     */
    void rejectMerchant(Long merchantId, String remark);
}
