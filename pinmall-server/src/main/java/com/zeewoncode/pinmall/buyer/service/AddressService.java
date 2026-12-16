package com.zeewoncode.pinmall.buyer.service;

import com.zeewoncode.pinmall.dto.AddressDTO;
import com.zeewoncode.pinmall.vo.AddressVO;

import java.util.List;

/**
 * C端-收货地址模块
 */
public interface AddressService {

    /**
     * 获取收货地址列表
     * @param userId
     * @return
     */
    List<AddressVO> getAddresses(Long userId);

    /**
     * 添加收货地址
     * @param addressDTO
     * @param userId
     */
    void addAddress(AddressDTO addressDTO, Long userId);

    /**
     * 修改收货地址
     * @param addressDTO
     * @param userId
     */
    void updateAddress(AddressDTO addressDTO, Long userId);


    /**
     * 删除收货地址
     * @param addressId
     * @param userId
     */
    void deleteAddress(Long addressId, Long userId);

    /**
     * 设置默认收货地址
     * @param addressId
     */
    void setDefaultAddress(Long addressId, Long userId);

    /**
     * 获取收货地址详情
     * @param addressId
     * @param userId
     * @return
     */
    AddressVO getAddressDetail(Long addressId, Long userId);
}
