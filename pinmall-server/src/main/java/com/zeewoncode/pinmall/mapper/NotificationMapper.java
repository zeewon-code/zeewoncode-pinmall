package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.Notification;
import com.zeewoncode.pinmall.vo.NotificationVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 消息通知数据访问接口
 */
@Mapper
public interface NotificationMapper {
    /**
     * 查询通知列表
     * @param isRead
     * @param userId
     * @return
     */
    List<NotificationVO> listNotifications(Integer isRead, Long userId);

    /**
     * 查询未读通知数量
     * @param userId
     * @return
     */
    @Select("SELECT COUNT(*) FROM notification " +
            "WHERE user_id = #{userId} AND is_read = 0")
    Integer countUnreadNotifications(Long userId);

    /**
     * 根据通知id查询通知
     * @param id
     * @return
     */
    @Select("SELECT * FROM notification WHERE id = #{id}")
    Notification selectById(Long id);

    /**
     * 标记单条通知为已读
     * @param id
     * @return
     */
    @Update("UPDATE notification SET is_read = 1 WHERE id = #{id}")
    int markOneAsReadById(Long id);

    /**
     * 根据用户id和是否已读查询通知id列表
     * @param userId
     * @param isRead
     * @return
     */
    List<Long> selectIdsByUserIdAndIsRead(Long userId, Integer isRead);

    /**
     * 标记所有通知为已读
     * @param userId
     * @return
     */
    @Update("UPDATE notification SET is_read = 1 " +
            "WHERE user_id = #{userId} AND is_read = 0")
    int markAllAsReadByUserId(Long userId);

    /**
     * 删除单条通知
     * @param id
     * @return
     */
    @Delete("DELETE FROM notification WHERE id = #{id}")
    int deleteById(Long id);

    /**
     * 插入通知
     * @param n
     */
    void insert(Notification n);
}
