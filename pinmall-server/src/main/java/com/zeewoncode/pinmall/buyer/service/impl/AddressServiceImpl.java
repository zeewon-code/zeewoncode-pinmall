package com.zeewoncode.pinmall.buyer.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.entity.UserAddress;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.buyer.service.AddressService;
import com.zeewoncode.pinmall.mapper.AddressMapper;
import com.zeewoncode.pinmall.dto.AddressDTO;
import com.zeewoncode.pinmall.vo.AddressVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 买家收货地址业务实现
 */
@Service
public class AddressServiceImpl implements AddressService {

    /** 收货地址数据访问 */
    @Autowired
    private AddressMapper addressMapper;


    /**
     * 根据用户ID获取收货地址列表
     * @param userId
     * @return
     */
    @Override
    public List<AddressVO> getAddresses(Long userId) {
        List<UserAddress> userAddresses = addressMapper.selectAddressesByUserId(userId);
        List<AddressVO> addressVOList = userAddresses.stream().map(addr -> {
            AddressVO addressVO = BeanUtil.copyProperties(addr, AddressVO.class);
            Integer isDefault = addr.getIsDefault();
            addressVO.setIsDefault(Integer.valueOf(1).equals(isDefault));
            return addressVO;
        }).collect(Collectors.toList());
        return addressVOList;
    }

    /**
     * 添加收货地址
     */
    @Override
    @Transactional
    public void addAddress(AddressDTO addressDTO, Long userId) {
        UserAddress userAddress = new UserAddress();
        BeanUtils.copyProperties(addressDTO, userAddress);
        userAddress.setDeletedFlag(0);
        userAddress.setUserId(userId);
        if (addressDTO.getIsDefault() != null) {
            userAddress.setIsDefault(Boolean.TRUE.equals(addressDTO.getIsDefault()) ? 1 : 0);
        } else {
            userAddress.setIsDefault(0);
        }
        if (userAddress.getIsDefault() != null && userAddress.getIsDefault() == 1) {
            // 查找用户默认地址并修改成非默认（用户原本没有默认地址时更新 0 行属正常情况）
            addressMapper.updateAddressToNonDefault(userAddress);
        }
        // 插入新地址
        if (addressMapper.insertAddress(userAddress) <= 0) {
            throw new BaseException(ErrorCode.USER_ADDRESS_ADD_FAILED);
        }
    }

    /**
     * 修改收货地址
     * @param addressDTO
     */
    @Override
    @Transactional
    public void updateAddress(AddressDTO addressDTO, Long userId) {
        UserAddress userAddress = new UserAddress();
        BeanUtils.copyProperties(addressDTO, userAddress);
        userAddress.setDeletedFlag(0);
        userAddress.setUserId(userId);
        if (addressDTO.getIsDefault() != null) {
            userAddress.setIsDefault(Boolean.TRUE.equals(addressDTO.getIsDefault()) ? 1 : 0);
        } else {
            userAddress.setIsDefault(0);
        }
        if (userAddress.getIsDefault() != null && userAddress.getIsDefault() == 1) {
            // 用户原本没有默认地址时更新 0 行属正常情况
            addressMapper.updateAddressToNonDefault(userAddress);
        }
        // 修改收货地址
        if (addressMapper.updateUserAddress(userAddress) <= 0) {
            throw new BaseException(ErrorCode.USER_ADDRESS_UPDATE_FAILED);
        }
    }

    /**
     * 删除收货地址
     * @param id
     */
    @Override
    public void deleteAddress(Long id, Long userId) {
        UserAddress userAddress = addressMapper.selectById(id);
        if (userAddress == null || !userAddress.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.USER_ADDRESS_NOT_EXIST);
        }
        if (userAddress.getIsDefault() == 1) {
            throw new BaseException(ErrorCode.USER_ADDRESS_DEFAULT_CANNOT_DELETE);
        }
        if (addressMapper.deleteAddress(id, userId) <= 0) {
            throw new BaseException(ErrorCode.USER_ADDRESS_DELETE_FAILED);
        }
    }

    /**
     * 设置默认收货地址
     * @param id
     */
    @Override
    @Transactional
    public void setDefaultAddress(Long id, Long userId) {
        UserAddress userAddress = new UserAddress();
        userAddress.setId(id);
        userAddress.setIsDefault(1);
        userAddress.setUserId(userId);
        UserAddress userAddressDB = addressMapper.selectById(id);
        if (userAddressDB != null && userAddressDB.getIsDefault() == 1) {
            throw new BaseException(ErrorCode.USER_ADDRESS_ISDEFAULT_ALREADY);
        }
        // 用户原本没有默认地址时更新 0 行属正常情况
        addressMapper.updateAddressToNonDefault(userAddress);
        if (addressMapper.updateUserAddress(userAddress) <= 0) {
            throw new BaseException(ErrorCode.USER_ADDRESS_ISDEFAULT_FAILED);
        }
    }

    /**
     * 获取收货地址详情
     * @param addressId
     * @param userId
     * @return
     */
    @Override
    public AddressVO getAddressDetail(Long addressId, Long userId) {
        UserAddress userAddress = addressMapper.selectById(addressId);
        if (userAddress == null || !userAddress.getUserId().equals(userId)) {
            throw new BaseException(ErrorCode.USER_ADDRESS_NOT_EXIST);
        }
        return BeanUtil.copyProperties(userAddress, AddressVO.class);
    }
}
