package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.dto.GrouponCancelDTO;
import com.zeewoncode.pinmall.dto.GrouponInitiateDTO;
import com.zeewoncode.pinmall.dto.GrouponJoinDTO;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.GrouponInitiateVO;
import com.zeewoncode.pinmall.vo.GrouponInstanceVO;
import com.zeewoncode.pinmall.vo.GrouponJoinVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * C端-拼团模块
 */
@RestController
@RequestMapping("/api/groupons")
@Slf4j
public class GrouponController {

    /** 拼团服务 */
    @Autowired
    private com.zeewoncode.pinmall.buyer.service.GrouponService grouponService;


    /**
     * 拼团发起（团长下单）
     * @param grouponInitiateDTO
     * @return
     */
    @PostMapping("/initiate")
    public Result<GrouponInitiateVO> initiateGroupon(@RequestBody GrouponInitiateDTO grouponInitiateDTO, @AuthenticationPrincipal LoginUser loginUser) {
        log.info("拼团发起:{}", grouponInitiateDTO);
        return Result.success(grouponService.initiateGroupon(grouponInitiateDTO, loginUser.getUserId()));
    }

    /**
     * 拼团加入（团员下单）,进入他人团
     * @param instanceId
     * @param grouponJoinDTO
     * @return
     */
    @PostMapping("/{instanceId}/join")
    public Result<GrouponJoinVO> joinGroupon(
            @PathVariable @NotNull(message = "拼团实例ID不能为空") Long instanceId,
            @RequestBody @Valid GrouponJoinDTO grouponJoinDTO,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        log.info("拼团加入:{},{}", instanceId,grouponJoinDTO);
        return Result.success(grouponService.joinGroupon(instanceId, grouponJoinDTO, loginUser.getUserId()));
    }

    /**
     * 获取我的拼团列表
     * @return
     */
    @GetMapping("/mine")
    public Result<PageResult<GrouponInstanceVO>> getGrouponInstanceList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @AuthenticationPrincipal LoginUser loginUser) {
        log.info("获取我的拼团列表");
        return Result.success(grouponService.getGrouponInstanceList(page, size, loginUser.getUserId()));
    }

    /**
     * 取消拼团(团长取消拼团)
     * @param dto
     * @return
     */
    @PostMapping("/leader/cancel")
    public Result<Void> cancelGrouponByLeader(@RequestBody GrouponCancelDTO dto,
                                              @AuthenticationPrincipal LoginUser loginUser){
        log.info("团长取消拼团:{}", dto);
        grouponService.cancelGrouponByLeader(dto, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 团员取消拼团
     * @return
     */
    @PostMapping("/cancel")
    public Result<Void> cancelGroupon(@RequestBody GrouponCancelDTO dto,
                                @AuthenticationPrincipal LoginUser loginUser) {
        log.info("团员取消拼团：{}", dto);
        grouponService.cancelGroupon(dto, loginUser.getUserId());
        return Result.success();
    }

    /**
     * 商品进行中的拼团（凑人页）
     * @param id
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/{id}/spu")
    public Result<PageResult<GrouponInstanceVO>> getGrouponInstanceInSpu(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        log.info("商品进行中的拼团:{}", id);
        return Result.success(grouponService.getGrouponInstanceInSpu(id, page, size, loginUser.getUserId()));
    }

    /**
     * 获取拼团详情
     * @param instanceId
     * @return
     */
    @GetMapping("/{instanceId}")
    public Result<GrouponInstanceVO> getGrouponInstanceDetail(@PathVariable Long instanceId,
                                                              @AuthenticationPrincipal LoginUser loginUser) {
        log.info("获取拼团详情:{}", instanceId);
        return Result.success(grouponService.getGrouponInstanceDetail(instanceId, loginUser.getUserId()));
    }

}
