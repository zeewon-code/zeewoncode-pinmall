package com.zeewoncode.pinmall.merchant.controller;

import com.zeewoncode.pinmall.dto.GrouponCreateDTO;
import com.zeewoncode.pinmall.dto.SpuStatusDTO;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.GrouponAdminItemVO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * B端-拼团活动
 */
@RestController
@RequestMapping("/api/b/groupons")
@Slf4j
public class GrouponController {

    /** 商家拼团业务 */
    @Autowired
    private com.zeewoncode.pinmall.merchant.service.GrouponService grouponService;

    /**
     * 店家获取店铺拼团列表
     * @param status
     * @param page
     * @param size
     * @return
     */
    @GetMapping
    public Result<PageResult<GrouponAdminItemVO>> getGrouponsList(
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "10") Integer size,
            @AuthenticationPrincipal LoginUser loginUser
            ) {
        log.info("status:{}, page:{}, size:{}", status, page, size);
        return Result.success(grouponService.getGrouponsList(status, page, size, loginUser.getUserId()));
    }

    /**
     * 店家创建拼团活动
     * @param grouponCreateDTO
     * @return
     */
    @PostMapping
    public Result<Void> createGroupon(@Valid @RequestBody GrouponCreateDTO grouponCreateDTO,
                                @AuthenticationPrincipal LoginUser loginUser) {
        log.info("店家创建拼团活动：{}", grouponCreateDTO);
        grouponService.createGroupon(grouponCreateDTO, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 店铺获取拼团活动详情
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public Result<GrouponAdminItemVO> getGrouponDetail(@PathVariable Long id, @AuthenticationPrincipal LoginUser loginUser) {
        log.info("店铺获取拼团活动详情：{}", id);
        return Result.success(grouponService.getGrouponDetail(id, loginUser.getUserId()));
    }

    /**
     * 启用 / 停用拼团活动
     * @param id
     * @param dto
     * @return
     */
    @PutMapping("/{id}/status")
    public Result<Void> updateGrouponDefineStatus(
            @PathVariable Long id,
            @Valid @RequestBody SpuStatusDTO dto,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        log.info("启用 / 停用拼团活动: {}, {}", id, dto);
        grouponService.updateGrouponDefineStatus(id, dto, loginUser.getUserId());
        return Result.success();
    }
}
