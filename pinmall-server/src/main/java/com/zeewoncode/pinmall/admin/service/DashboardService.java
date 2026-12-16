package com.zeewoncode.pinmall.admin.service;

import com.zeewoncode.pinmall.vo.AdminDashboardVO;
import com.zeewoncode.pinmall.vo.RefundDashboardVO;

/**
 * 平台数据看板业务接口
 */
public interface DashboardService {
    /**
     * 获取平台看板数据
     * @return
     */
    AdminDashboardVO getDashboardData();

    /**
     * 获取退货退款运营看板
     * @return
     */
    RefundDashboardVO getRefundDashboardData();
}
