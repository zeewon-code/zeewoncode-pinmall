package com.zeewoncode.pinmall.merchant.service.support;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 快递公司静态字典。
 * 当前不落库，后续如果需要后台维护，可替换为数据库查询。
 */
@Component
public class LogisticsCompanyCatalog {

    public record LogisticsCompany(String code, String name) {
    }

    private static final List<LogisticsCompany> COMPANIES = List.of(
            new LogisticsCompany("SF", "顺丰速运"),
            new LogisticsCompany("ZTO", "中通快递"),
            new LogisticsCompany("YTO", "圆通速递"),
            new LogisticsCompany("YD", "韵达快递"),
            new LogisticsCompany("STO", "申通快递"),
            new LogisticsCompany("JD", "京东物流"),
            new LogisticsCompany("EMS", "中国邮政")
    );

    public List<LogisticsCompany> list() {
        return COMPANIES;
    }

    /**
     * 兼容名称和编码，历史调用传 "SF" 或 "顺丰速运" 都允许。
     */
    public boolean contains(String value) {
        if (value == null) {
            return false;
        }
        return COMPANIES.stream()
                .anyMatch(c -> c.code().equals(value) || c.name().equals(value));
    }
}
