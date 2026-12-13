package com.zeewoncode.pinmall.admin.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.entity.Merchant;
import com.zeewoncode.pinmall.admin.service.MerchantService;
import com.zeewoncode.pinmall.cache.MerchantCacheEvictor;
import com.zeewoncode.pinmall.mapper.MerchantMapper;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.task.PushNotificationService;
import com.zeewoncode.pinmall.vo.MerchantVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@Slf4j
public class MerchantServiceImpl implements MerchantService {

    @Autowired
    private MerchantMapper merchantMapper;
    @Autowired
    private MerchantCacheEvictor merchantCacheEvictor;
    @Autowired
    private PushNotificationService pushNotificationService;


    /**
     * 获取店铺列表
     * @param status
     * @param keyword
     * @param page
     * @param size
     * @return
     */
    @Override
    public PageResult<MerchantVO> getMerchantsList(Integer status, Integer auditStatus,
                                                   String keyword, Integer page, Integer size) {
        PageHelper.startPage(page, size);
        List<MerchantVO> merchantVOList = merchantMapper.selectList(status, auditStatus, keyword);
        PageInfo<MerchantVO> pageInfo = new PageInfo<>(merchantVOList);
        if (merchantVOList == null || merchantVOList.size() == 0) {
            return PageResult.empty(pageInfo);
        }
        return PageResult.of(pageInfo, merchantVOList);
    }

    /**
     * 获取店铺详情
     * @param id
     * @return
     */
    @Override
    public MerchantVO getMerchantDetail(Long id) {
        Merchant merchant = merchantMapper.selectMerchantById(id);
        if (merchant == null || merchant.getDeletedFlag() != 0) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        MerchantVO merchantVO = BeanUtil.copyProperties(merchant, MerchantVO.class);
        return merchantVO;
    }

    /**
     * 关店 / 恢复营业
     * @param merchantId
     * @param status
     */
    @Override
    public void updateMerchantStatus(Long merchantId, Integer status) {
        Merchant merchant = merchantMapper.selectMerchantById(merchantId);
        if (merchant == null || merchant.getDeletedFlag() != 0) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        if (!Integer.valueOf(1).equals(merchant.getAuditStatus())) {
            throw new BaseException(ErrorCode.MERCHANT_APPLY_NOT_APPROVED);
        }
        if (merchantMapper.updateMerchantStatus(merchantId, status) == 0) {
            throw new BaseException(ErrorCode.MERCHANT_UPDATE_FAILED);
        }
        merchantCacheEvictor.evictStatusChange(merchantId);
    }

    @Override
    public void approveMerchant(Long merchantId) {
        Merchant merchant = merchantMapper.selectMerchantById(merchantId);
        if (merchant == null || merchant.getDeletedFlag() != 0) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        if (!Integer.valueOf(0).equals(merchant.getAuditStatus())) {
            throw new BaseException(ErrorCode.MERCHANT_AUDIT_FAILED, "该申请已审核");
        }
        if (merchantMapper.approveApply(merchantId) != 1) {
            throw new BaseException(ErrorCode.MERCHANT_AUDIT_FAILED);
        }
        sendAuditNotification(merchant, true, null);
    }

    @Override
    public void rejectMerchant(Long merchantId, String remark) {
        Merchant merchant = merchantMapper.selectMerchantById(merchantId);
        if (merchant == null || merchant.getDeletedFlag() != 0) {
            throw new BaseException(ErrorCode.MERCHANT_NOT_EXIST);
        }
        if (!Integer.valueOf(0).equals(merchant.getAuditStatus())) {
            throw new BaseException(ErrorCode.MERCHANT_AUDIT_FAILED, "该申请已审核");
        }
        String reason = StringUtils.hasText(remark) ? remark.trim() : "资料不符合开店要求";
        if (merchantMapper.rejectApply(merchantId, reason) != 1) {
            throw new BaseException(ErrorCode.MERCHANT_AUDIT_FAILED);
        }
        sendAuditNotification(merchant, false, reason);
    }

    private void sendAuditNotification(Merchant merchant, boolean approved, String reason) {
        try {
            String title = approved ? "开店申请已通过" : "开店申请未通过";
            String content = approved
                    ? "您的店铺「" + merchant.getShopName() + "」已通过审核，请前往个人中心确认开店"
                    : "您的店铺「" + merchant.getShopName() + "」未通过审核：" + reason;
            pushNotificationService.send(
                    merchant.getUserId(),
                    NotificationType.SYSTEM.getType(),
                    title,
                    content,
                    NotificationType.SYSTEM.getBizType(),
                    merchant.getId());
        } catch (Exception e) {
            log.warn("发送开店审核通知失败: merchantId={}", merchant.getId(), e);
        }
    }

}
