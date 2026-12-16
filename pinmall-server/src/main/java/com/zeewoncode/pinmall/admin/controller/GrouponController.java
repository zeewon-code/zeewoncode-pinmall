package com.zeewoncode.pinmall.admin.controller;

import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.GrouponAdminItemVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A端-拼团监管
 */
@RestController
@RequestMapping("/api/a/groupons")
@Slf4j
public class GrouponController {

    /** 拼团活动业务 */
    @Autowired
    private com.zeewoncode.pinmall.admin.service.GrouponService grouponService;

    /**
     * 拼团活动监控列表
     * @param page
     * @param size
     * @return
     */
    @GetMapping
    public Result<PageResult<GrouponAdminItemVO>> listGroupon(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size
    ) {
        log.info("获取拼团活动监控列表");
        return Result.success(grouponService.listGroupon(page, size));
    }
}
