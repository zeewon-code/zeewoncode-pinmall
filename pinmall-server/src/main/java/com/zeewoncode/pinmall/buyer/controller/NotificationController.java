package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.buyer.service.NotificationService;
import com.zeewoncode.pinmall.security.LoginUser;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.result.Result;
import com.zeewoncode.pinmall.vo.NotificationVO;
import jakarta.validation.constraints.Max;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * C端-消息通知模块
 */
@RestController
@RequestMapping("/api/notifications")
@Slf4j
@Validated
public class NotificationController {

    /** 消息通知服务 */
    @Autowired
    private NotificationService notificationService;

    /**
     * 分页查询通知列表
     * @param page
     * @param size
     * @param isRead
     * @param loginUser
     * @return
     */
    @GetMapping
    public Result<PageResult<NotificationVO>> listNotifications(@RequestParam(defaultValue = "1") Integer page,
                                                                @RequestParam(defaultValue = "10") @Max(value = 50, message = "页大小不能超过50") Integer size,
                                                                @RequestParam(required = false) Integer isRead,
                                                                @AuthenticationPrincipal LoginUser loginUser) {
        log.info("分页查询通知列表: 页码{}, 每页数量{}, 是否已读{}", page, size, isRead);
        log.info("分页查询通知列表: 页码{}, 每页数量{}, 是否已读{}, 用户ID{}", page, size, isRead, loginUser.getUserId());
        return Result.success(notificationService.listNotifications(page, size, isRead, loginUser.getUserId()));
    }

    /**
     * 查询未读通知数量
     * @param loginUser
     * @return
     */
    @GetMapping("/unread-count")
    public Result<Integer> countUnreadNotifications(@AuthenticationPrincipal LoginUser loginUser) {
        log.info("查询未读通知数量: 用户ID{}", loginUser.getUserId());
        return Result.success(notificationService.countUnreadNotifications(loginUser.getUserId()));
    }

    /**
     * 标记单条通知为已读
     * @param id
     * @param loginUser
     * @return
     */
    @PostMapping("/{id}/read")
    public Result<String> markOneAsRead(@PathVariable Long id,
                                      @AuthenticationPrincipal LoginUser loginUser) {
        log.info("标记单条通知为已读: 用户ID{}, 通知ID{}", loginUser.getUserId(), id);
        notificationService.markOneAsRead(id, loginUser.getUserId());
        return Result.success("标记已读成功");
    }

    /**
     * 标记所有通知为已读
     * @param loginUser
     * @return
     */
    @PostMapping("/read-all")
    public Result<String> markAllAsRead(@AuthenticationPrincipal LoginUser loginUser) {
        log.info("标记所有通知为已读: 用户ID{}", loginUser.getUserId());
        notificationService.markAllAsRead(loginUser.getUserId());
        return Result.success("已全部标记已读");
    }

    /**
     * 删除单条通知
     * @param id
     * @param loginUser
     * @return
     */
    @DeleteMapping("/{id}")
    public Result<String> deleteOne(@PathVariable Long id,
                                   @AuthenticationPrincipal LoginUser loginUser) {
        log.info("删除单条通知: 用户ID{}, 通知ID{}", loginUser.getUserId(), id);
        notificationService.deleteOne(id, loginUser.getUserId());
        return Result.success("删除成功");
    }
}
