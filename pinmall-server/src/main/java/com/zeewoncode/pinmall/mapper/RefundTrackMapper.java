package com.zeewoncode.pinmall.mapper;

import com.zeewoncode.pinmall.entity.RefundTrack;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 退款进度轨迹数据访问接口
 */
@Mapper
public interface RefundTrackMapper {

    /**
     * 写入轨迹节点，同一退款单同一节点只保留一条
     */
    @Insert("INSERT IGNORE INTO refund_track (refund_id, status, description, happened_at) " +
            "VALUES (#{refundId}, #{status}, #{description}, #{happenedAt})")
    int insertIgnore(RefundTrack track);

    /**
     * 查询某退款单的退货物流轨迹
     */
    @Select("SELECT * FROM refund_track WHERE refund_id = #{refundId} " +
            "ORDER BY happened_at ASC, id ASC")
    List<RefundTrack> selectByRefundId(Long refundId);
}
