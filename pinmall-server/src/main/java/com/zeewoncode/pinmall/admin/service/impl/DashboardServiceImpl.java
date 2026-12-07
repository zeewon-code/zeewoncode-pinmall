package com.zeewoncode.pinmall.admin.service.impl;


import com.zeewoncode.pinmall.admin.service.DashboardService;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.mapper.OrderMapper;
import com.zeewoncode.pinmall.mapper.RefundMapper;
import com.zeewoncode.pinmall.mapper.SpuMapper;
import com.zeewoncode.pinmall.mapper.UserMapper;
import com.zeewoncode.pinmall.vo.AdminDashboardVO;
import com.zeewoncode.pinmall.vo.MerchantRefundRank;
import com.zeewoncode.pinmall.vo.OrderStatusDist;
import com.zeewoncode.pinmall.vo.RefundDashboardVO;
import com.zeewoncode.pinmall.vo.RefundStatusDist;
import com.zeewoncode.pinmall.vo.RefundSummaryVO;
import com.zeewoncode.pinmall.vo.RefundTrendItem;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardServiceImpl implements DashboardService {

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private SpuMapper spuMapper;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private RefundMapper refundMapper;

    /**
     * 获取平台看板数据
     * @return
     */
    @Override
    public AdminDashboardVO getDashboardData() {
        // userCount, merchantCount, spuCount, totalOrderCount, todayOrderCount
        // todayPaidOrderCount, todayGmv, totalGmv
        // orderStatusDist
        // userCount
        Long userCount = userMapper.selectCountByUserType(1);
        // merchantCount
        Long merchantCount = merchantMapper.selectCount();
        // spuCount
        Long spuCount = spuMapper.selectCount();
        // totalOrderCount
        Long totalOrderCount = orderMapper.selectOrderCount(null, null);
        // todayOrderCount
        LocalDateTime now = LocalDate.now().atStartOfDay();
        LocalDateTime nowPlusOneDay = now.plusDays(1);
        Long todayOrderCount = orderMapper.selectOrderCount(now, nowPlusOneDay);
        // todayPaidOrderCount
        Long todayPaidOrderCount = orderMapper.selectPaidCount(now, nowPlusOneDay);
        // todayGmv
        BigDecimal todayGmv = orderMapper.selectGmv(now, nowPlusOneDay).setScale(2, RoundingMode.HALF_UP);
        // totalGmv
        BigDecimal totalGmv = orderMapper.selectGmv(null, null).setScale(2, RoundingMode.HALF_UP);
        // orderStatusDist
        List<OrderStatusDist> dist = orderMapper.selectOrderStatusDist();
        AdminDashboardVO adminDashboard = AdminDashboardVO.builder()
                .userCount(userCount)
                .merchantCount(merchantCount)
                .spuCount(spuCount)
                .totalOrderCount(totalOrderCount)
                .todayOrderCount(todayOrderCount)
                .todayPaidOrderCount(todayPaidOrderCount)
                .todayGmv(todayGmv)
                .totalGmv(totalGmv)
                .orderStatusDist(dist)
                .build();
        if (dist.size() < 6) {
            List<Integer> all = Arrays.asList(0,1,2,3,4,5);
            List<Integer> exist = new ArrayList<>();
            List<Integer> res = new ArrayList<>();
            for (OrderStatusDist item : dist) exist.add(item.getStatus());
            for (Integer num : all) {
                // 如果exist里面不包含这个元素，就add进去
                if (!exist.contains(num)) res.add(num);
            }

            for (Integer code : res) {
                OrderStatusDist orderStatusDist = new OrderStatusDist(
                        code,
                        0L,
                        OrderStatusEnum.getByCode(code).getDesc()
                );
                dist.add(orderStatusDist);
            }
            adminDashboard.setOrderStatusDist(dist);
        }
        dist.sort(Comparator.comparingInt(OrderStatusDist::getStatus));
        return adminDashboard;
    }

    @Override
    public RefundDashboardVO getRefundDashboardData() {
        RefundSummaryVO summary = refundMapper.selectRefundSummary();
        if (summary == null) {
            summary = new RefundSummaryVO();
        }

        // 近7天趋势，缺失日期补0
        LocalDate today = LocalDate.now();
        List<RefundTrendItem> rawTrend = refundMapper.selectRefundTrend(today.minusDays(6).atStartOfDay());
        Map<String, RefundTrendItem> trendMap = new HashMap<>();
        for (RefundTrendItem item : rawTrend) {
            trendMap.put(item.getDate(), item);
        }
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd");
        List<RefundTrendItem> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            String date = today.minusDays(i).format(formatter);
            RefundTrendItem item = trendMap.get(date);
            if (item == null) {
                item = RefundTrendItem.builder()
                        .date(date)
                        .count(0L)
                        .amount(BigDecimal.ZERO)
                        .build();
            }
            trend.add(item);
        }

        // 状态分布，缺失状态补0
        Map<Integer, RefundStatusDist> distMap = new HashMap<>();
        for (RefundStatusDist item : refundMapper.selectRefundStatusDist()) {
            distMap.put(item.getStatus(), item);
        }
        String[] statusNames = {"待商家处理", "退款/退货中", "退款成功", "商家拒绝", "用户撤销"};
        List<RefundStatusDist> statusDist = new ArrayList<>();
        for (int status = 0; status <= 4; status++) {
            RefundStatusDist item = distMap.get(status);
            if (item == null) {
                item = RefundStatusDist.builder()
                        .status(status)
                        .count(0L)
                        .amount(BigDecimal.ZERO)
                        .build();
            }
            item.setStatusName(statusNames[status]);
            statusDist.add(item);
        }

        List<MerchantRefundRank> merchantRank = refundMapper.selectMerchantRefundRank(5);

        return RefundDashboardVO.builder()
                .totalRefundCount(summary.getTotalCount())
                .totalRefundAmount(summary.getTotalAmount())
                .pendingRefundCount(summary.getPendingCount())
                .returnRefundCount(summary.getReturnCount())
                .returnInProgressCount(summary.getReturnInProgressCount())
                .returnCompletedCount(summary.getReturnCompletedCount())
                .trend(trend)
                .statusDist(statusDist)
                .merchantRank(merchantRank)
                .build();
    }

    @Getter
    private enum OrderStatusEnum {
        WAIT_PAY(0, "待付款"),
        WAIT_SEND(1, "待发货"),
        WAIT_RECEIVE(2, "待收货"),
        COMPLETED(3, "已完成"),
        CANCELLED(4, "已取消"),
        CLOSED_TIMEOUT(5, "已关闭(超时)"),
        WAIT_GROUPON(6, "待成团");

        private final Integer code;
        private final String desc;

        OrderStatusEnum(Integer code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        // 根据code查找枚举（循环遍历，就是前面讲的循环+枚举）
        public static OrderStatusEnum getByCode(Integer code) {
            for (OrderStatusEnum status : OrderStatusEnum.values()) {
                if (status.getCode().equals(code)) {
                    return status;
                }
            }
            return null;
        }
    }

}
