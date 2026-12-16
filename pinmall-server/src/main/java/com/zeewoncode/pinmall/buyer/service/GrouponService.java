package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.dto.GrouponCancelDTO;
import com.zeewoncode.pinmall.dto.GrouponInitiateDTO;
import com.zeewoncode.pinmall.dto.GrouponJoinDTO;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.vo.GrouponInitiateVO;
import com.zeewoncode.pinmall.vo.GrouponInstanceVO;
import com.zeewoncode.pinmall.vo.GrouponJoinVO;

/**
 * 买家拼团业务接口
 */
public interface GrouponService {
    /**
     * 拼团发起（团长下单）
     * @param grouponInitiateDTO
     * @param userId
     * @return
     */
    GrouponInitiateVO initiateGroupon(GrouponInitiateDTO grouponInitiateDTO,
                                      Long userId);

    /**
     * 拼团加入（团员下单）,进入他人团
     * @param instanceId
     * @param grouponJoinDTO
     * @param userId
     * @return
     */
    GrouponJoinVO joinGroupon(Long instanceId,
                              GrouponJoinDTO grouponJoinDTO,
                              Long userId);

    /**
     * 获取我的拼团列表
     * @param pageNum
     * @param pageSize
     * @param userId
     * @return
     */
    PageResult<GrouponInstanceVO> getGrouponInstanceList(Integer pageNum, Integer pageSize,
                                                         Long userId);

    /**
     * 取消拼团(团长取消拼团)
     * @param dto
     * @param userId
     */
    void cancelGrouponByLeader(GrouponCancelDTO dto, Long userId);

    /**
     * 团员取消拼团
     * @param dto
     * @param userId
     */
    void cancelGroupon(GrouponCancelDTO dto, Long userId);

    /**
     * 商品进行中的拼团（凑人页）
     * @param id
     * @param page
     * @param size
     * @return
     */
    PageResult<GrouponInstanceVO> getGrouponInstanceInSpu(Long id, Integer page, Integer size, Long userId);

    /**
     * 获取拼团详情
     * @param instanceId
     * @return
     */
    GrouponInstanceVO getGrouponInstanceDetail(Long instanceId, Long userId);
}
