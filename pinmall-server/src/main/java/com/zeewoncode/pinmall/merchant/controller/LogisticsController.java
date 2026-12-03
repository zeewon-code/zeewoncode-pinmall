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

    private final LogisticsCompanyCatalog catalog;

    @GetMapping("/companies")
    public Result<List<LogisticsCompanyCatalog.LogisticsCompany>> companies() {
        return Result.success(catalog.list());
    }
}
