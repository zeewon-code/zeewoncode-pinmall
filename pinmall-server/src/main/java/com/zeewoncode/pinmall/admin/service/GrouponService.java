package com.zeewoncode.pinmall.admin.service;

import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.GrouponAdminItemVO;

/**
 * 平台拼团活动监控业务接口
 */
public interface GrouponService {
    /**
     * 获取拼团活动监控列表
     * @param page
     * @param size
     * @return
     */
    PageResult<GrouponAdminItemVO> listGroupon(Integer page, Integer size);
}
