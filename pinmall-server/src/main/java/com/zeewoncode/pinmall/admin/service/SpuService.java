package com.zeewoncode.pinmall.admin.service;

import com.zeewoncode.pinmall.dto.SpuStatusDTO;
import com.zeewoncode.pinmall.entity.SpuCard;
import com.zeewoncode.pinmall.result.PageResult;



/**
 * 平台商品监督业务接口
 */
public interface SpuService {

    /**
     * 获取商品监督列表
     * @param merchantId
     * @param status
     * @param categoryId
     * @param page
     * @param size
     * @return
     */
    PageResult<SpuCard> listAllSpuCards(Long merchantId, Integer status, Long categoryId, Integer page, Integer size);


    /**
     * 强制下架 / 恢复（平台兜底）
     * @param spuId
     * @param dto
     * @return
     */
    void PlatformForceControl(Long spuId, SpuStatusDTO dto);
}
