package com.zeewoncode.pinmall.merchant.controller;

import com.zeewoncode.pinmall.merchant.service.support.LogisticsCompanyCatalog;
import com.zeewoncode.pinmall.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * B端-物流基础数据
 */
@RestController
@RequestMapping("/api/b/logistics")
@RequiredArgsConstructor
public class LogisticsController {

    /** 快递公司字典 */
    private final LogisticsCompanyCatalog catalog;

    /**
     * 查询支持的快递公司字典列表。
     * 返回静态字典中的编码与名称，供商家发货时选择快递公司使用。
     *
     * @return 快递公司列表（编码 code + 名称 name）
     */
    @GetMapping("/companies")
    public Result<List<LogisticsCompanyCatalog.LogisticsCompany>> companies() {
        return Result.success(catalog.list());
    }
}
