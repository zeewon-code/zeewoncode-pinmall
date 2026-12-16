package com.zeewoncode.pinmall.merchant.service;


import com.zeewoncode.pinmall.dto.SkuDTO;
import com.zeewoncode.pinmall.dto.SkuUpdateDTO;
import com.zeewoncode.pinmall.dto.SpuStatusDTO;
import com.zeewoncode.pinmall.dto.StockDTO;

/**
 * 商家商品规格管理业务接口
 */
public interface SkuService {

    /**
     * 新增商品规格
     * @param id
     * @param dto
     * @param userId
     */
    void addSku(Long id, SkuDTO dto, Long userId);

    /**
     * 修改商品规格
     * @param skuId
     * @param dto
     * @param userId
     */
    void editSku(Long skuId, SkuUpdateDTO dto, Long userId);

    /**
     * 删除商品规格
     * @param id
     * @param userId
     */
    void deleteSku(Long id, Long userId);

    /**
     * 修改商品规格库存
     * @param id
     * @param dto
     * @param userId
     */
    void updateStock(Long id, StockDTO dto, Long userId);

    /**
     * 修改商品规格状态
     * @param id
     * @param dto
     * @param userId
     */
    void updateSkuStatus(Long id, SpuStatusDTO dto, Long userId);
}
