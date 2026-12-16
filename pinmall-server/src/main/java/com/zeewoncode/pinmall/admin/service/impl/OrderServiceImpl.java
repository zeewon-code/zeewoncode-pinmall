package com.zeewoncode.pinmall.admin.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.entity.OrderCard;
import com.zeewoncode.pinmall.admin.service.OrderService;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import com.zeewoncode.pinmall.mapper.RefundMapper;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.RefundVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 平台订单管理业务实现
 */
@Service
public class OrderServiceImpl implements OrderService {

    /** 订单数据访问 */
    @Autowired
    private OrderMapper orderMapper;
    /** 退款单数据访问 */
    @Autowired
    private RefundMapper refundMapper;

    /**
     * 全平台订单查询
     * @param merchantId
     * @param status
     * @param startTime
     * @param endTime
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<OrderCard> selectOrders(Long merchantId, Integer status, LocalDateTime startTime,
                                              LocalDateTime endTime, Integer page, Integer size) {
        // 1.启动分页
        PageHelper.startPage(page, size);
        // 2.查询订单列表
        List<OrderCard> orderList = orderMapper.selectOrderList(null, status, merchantId, startTime, endTime);
        // 3.包装分页结果
        PageInfo<OrderCard> pageInfo = new PageInfo<>(orderList);
        if (orderList.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        return PageResult.of(pageInfo, orderList);
    }

    /**
     * 全平台退款查询
     * @param status
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<RefundVO> selectRefunds(Integer status, Integer page, Integer size) {
        PageHelper.startPage(page,size);
        List<RefundVO> refundVOs = refundMapper.selectRefundVOsByStatus(status);
        PageInfo<RefundVO> pageInfo = new PageInfo<>(refundVOs);
        if (refundVOs.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        for (RefundVO refundVO : refundVOs) {
            refundVO.setStatusText(refundStatusText(refundVO.getStatus()));
        }
        return PageResult.of(pageInfo, refundVOs);
    }

    // 退款状态文案
    private String refundStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "待商家处理";
            case 1 -> "退款中";
            case 2 -> "退款成功";
            case 3 -> "商家拒绝";
            case 4 -> "用户撤销";
            default -> "未知";
        };
    }

}
