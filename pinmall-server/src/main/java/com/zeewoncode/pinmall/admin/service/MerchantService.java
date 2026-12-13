package com.zeewoncode.pinmall.admin.service;

import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.MerchantVO;

public interface MerchantService {

    /**
     * 获取店铺列表
     * @param status
     * @param keyword
     * @param page
     * @param size
     * @return
     */
    PageResult<MerchantVO> getMerchantsList(Integer status, Integer auditStatus,
                                            String keyword, Integer page, Integer size);

    /**
     * 获取店铺详情
     * @param id
     * @return
     */
    MerchantVO getMerchantDetail(Long id);

    /**
     * 关店 / 恢复营业
     * @param merchantId
     * @param status
     */
    void updateMerchantStatus(Long merchantId, Integer status);

    /**
     * 审核通过开店申请
     * @param merchantId
     */
    void approveMerchant(Long merchantId);

    /**
     * 审核拒绝开店申请
     * @param merchantId
     * @param remark
     */
    void rejectMerchant(Long merchantId, String remark);
}
