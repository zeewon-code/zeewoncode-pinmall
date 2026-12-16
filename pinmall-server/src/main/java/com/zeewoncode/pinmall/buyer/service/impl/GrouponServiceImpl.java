package com.zeewoncode.pinmall.buyer.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.constant.NotificationType;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.dto.GrouponCancelDTO;
import com.zeewoncode.pinmall.dto.GrouponInitiateDTO;
import com.zeewoncode.pinmall.dto.GrouponJoinDTO;
import com.zeewoncode.pinmall.dto.OrderItemDTO;
import com.zeewoncode.pinmall.entity.*;
import com.zeewoncode.pinmall.buyer.service.GrouponService;
import com.zeewoncode.pinmall.mapper.*;
import com.zeewoncode.pinmall.mapper.po.InstanceRef;
import com.zeewoncode.pinmall.support.MerchantGuard;
import com.zeewoncode.pinmall.support.BalanceService;
import com.zeewoncode.pinmall.task.PushNotificationService;
import com.zeewoncode.pinmall.task.GrouponExpireService;
import com.zeewoncode.pinmall.result.PageResult;
import com.zeewoncode.pinmall.utils.SafeCollectors;
import com.zeewoncode.pinmall.utils.SnowflakeIdGenerator;
import com.zeewoncode.pinmall.vo.GrouponInitiateVO;
import com.zeewoncode.pinmall.vo.GrouponInstanceVO;
import com.zeewoncode.pinmall.vo.GrouponJoinVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 买家拼团业务实现
 */
@Service
@Slf4j
public class GrouponServiceImpl implements GrouponService {

    /** 拼团数据访问 */
    @Autowired
    private GrouponMapper grouponMapper;
    /** 雪花算法 ID 生成器 */
    @Autowired
    private SnowflakeIdGenerator snowflakeIdGenerator;
    /** 商品 SPU 数据访问 */
    @Autowired
    private SpuMapper spuMapper;
    /** 收货地址数据访问 */
    @Autowired
    private AddressMapper addressMapper;
    /** 商品 SKU 数据访问 */
    @Autowired
    private SkuMapper skuMapper;
    /** 订单数据访问 */
    @Autowired
    private OrderMapper orderMapper;
    /** 用户数据访问 */
    @Autowired
    private UserMapper userMapper;
    /** 站内消息推送服务 */
    @Autowired
    private PushNotificationService pushNotificationService;
    /** 支付单数据访问 */
    @Autowired
    private PaymentMapper paymentMapper;
    /** 用户余额服务 */
    @Autowired
    private BalanceService balanceService;
    /** 拼团过期处理服务 */
    @Autowired
    private GrouponExpireService grouponExpireService;
    /** 商家状态校验器 */
    @Autowired
    private MerchantGuard merchantGuard;

    /**
     * 拼团发起（团长下单）
     * @param grouponInitiateDTO
     * @return
     */
    @Override
    @Transactional
    public GrouponInitiateVO initiateGroupon(GrouponInitiateDTO grouponInitiateDTO, Long userId) {
        Long defineId = grouponInitiateDTO.getDefineId();
        LocalDateTime now = LocalDateTime.now();
        // 校验该拼团活动是否存在
        GrouponDefine define = grouponMapper.selectGrouponDefineById(defineId);
        if (define == null) throw new BaseException(ErrorCode.GROUPON_DEFINE_NOT_EXIST);
        if (define.getStartTime().isAfter(now) || define.getStatus() != 1) throw new BaseException(ErrorCode.GROUPON_DEFINE_NOT_START);
        if (define.getEndTime().isBefore(now)) throw new BaseException(ErrorCode.GROUPON_DEFINE_END);
        Spu spu = spuMapper.getSpuById(define.getSpuId());
        if (spu == null) throw new BaseException(ErrorCode.SPU_NOT_EXIST);
        merchantGuard.ensureActive(spu.getMerchantId());
        // 判断是否已经用户目前是否已经开起了拼团活动，
        // 如果已经发起该款商品活动且同商品拼团未结束；则不允许再发起新的同款商品的拼团活动
        GrouponInstance instanceDb = grouponMapper.selectGrouponInstanceByDefineIdAndLeaderUserId(defineId, userId);
        if (instanceDb != null && (instanceDb.getStatus() == 0 || instanceDb.getStatus() == 4))
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_USING);
        List<OrderItemDTO> list = new ArrayList<>();
        list.add(OrderItemDTO.builder()
                .skuId(define.getSkuId())
                .quantity(grouponInitiateDTO.getQuantity())
                .build());
        int lock = skuMapper.lockStock(list);
        if (lock == 0) throw new BaseException(ErrorCode.SKU_NOT_ENOUGH);
        // 创建拼团实例
        // targetCount拼团人数
        Integer targetCount = define.getTargetCount();
        GrouponInstance grouponInstance = GrouponInstance.builder()
                .defineId(defineId)
                .leaderUserId(userId)
                .currentCount(0)
                .targetCount(targetCount)
                .status(4)
                .expireAt(now.plusHours(define.getExpireHours()).truncatedTo(ChronoUnit.SECONDS))
                .build();
        if (grouponMapper.insertGrouponInstance(grouponInstance) != 1)
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_CREATE_FAILED);
        // 按拼团价下单并关联GrouponInstanceId
        // 插入订单表orders和order_item表
        Integer quantity = grouponInitiateDTO.getQuantity();
        Long addressId = grouponInitiateDTO.getAddressId();
        Order order = insertOrder(userId, define, addressId, quantity, grouponInstance);
        insertOrderItem(order, define, quantity);
        GrouponInitiateVO grouponInitiateVO = new GrouponInitiateVO();
        BeanUtils.copyProperties(grouponInstance, grouponInitiateVO);
        grouponInitiateVO.setInstanceId(grouponInstance.getId());
        grouponInitiateVO.setOrderNo(order.getOrderNo());
        grouponInitiateVO.setGroupPrice(define.getGroupPrice());
        grouponInitiateVO.setPayableAmount(order.getPayableAmount());
        return grouponInitiateVO;
    }

    /**
     * 插入订单表
     * @param userId
     * @param define
     * @param addressId
     * @param quantity
     * @param grouponInstance
     */
    public Order insertOrder(Long userId, GrouponDefine define, Long addressId,
                             Integer quantity, GrouponInstance grouponInstance) {
        Order order = new Order();
        order.setUserId(userId);
        order.setOrderNo(String.valueOf(snowflakeIdGenerator.nextId()));
        Spu spu = spuMapper.getSpuById(define.getSpuId());
        order.setMerchantId(spu.getMerchantId());
        order.setAddressId(addressId);
        UserAddress userAddress = addressMapper.selectById(addressId);
        order.setReceiverName(userAddress.getReceiverName());
        order.setReceiverPhone(userAddress.getReceiverPhone());
        order.setReceiverAddress(userAddress.getProvince() + userAddress.getCity() +
                userAddress.getDistrict() + userAddress.getDetail());
        BigDecimal quantityValue = BigDecimal.valueOf(quantity);
        BigDecimal goodsAmount = define.getGroupPrice().multiply(quantityValue)
                .setScale(2, RoundingMode.HALF_UP);
        // 拼团商品同样按商品设置的包邮规则计算运费
        BigDecimal shippingFee = Integer.valueOf(1).equals(spu.getFreeShipping())
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : (spu.getShippingFee() == null ? BigDecimal.ZERO : spu.getShippingFee())
                        .setScale(2, RoundingMode.HALF_UP);
        order.setShippingFee(shippingFee);
        order.setPayableAmount(goodsAmount.add(shippingFee).setScale(2, RoundingMode.HALF_UP));
        BigDecimal price = skuMapper.selectSkuById(define.getSkuId()).getPrice();
        BigDecimal totalAmount = price.multiply(quantityValue).setScale(2, RoundingMode.HALF_UP);
        order.setTotalAmount(totalAmount);
        order.setDiscountAmount(totalAmount.subtract(goodsAmount).setScale(2, RoundingMode.HALF_UP));
        order.setGrouponInstanceId(grouponInstance.getId());
        order.setStatus(0);
        if (orderMapper.insert(order) != 1) throw new BaseException(ErrorCode.ORDER_CREATE_FAILED);
        return order;
    }

    /**
     * 插入订单项表
     * @param order
     * @param define
     * @param quantity
     * @return
     */
    public void insertOrderItem(Order order, GrouponDefine define, Integer quantity) {
        OrderItem orderItem = new OrderItem();
        orderItem.setOrderId(order.getId());
        orderItem.setSkuId(define.getSkuId());
        orderItem.setSpuId(define.getSpuId());
        Spu spuById = spuMapper.getSpuById(define.getSpuId());
        orderItem.setTitle(spuById.getTitle());
        Sku sku = skuMapper.selectSkuById(define.getSkuId());
        orderItem.setSpecs(sku.getSpecs());
        orderItem.setImage(sku.getImage() != null && !sku.getImage().isBlank()
                ? sku.getImage() : spuById.getMainImage());
        BigDecimal groupPrice = define.getGroupPrice().setScale(2, RoundingMode.HALF_UP);
        orderItem.setPrice(groupPrice);
        orderItem.setQuantity(quantity);
        BigDecimal amout = groupPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        orderItem.setAmount(amout);
        if (orderMapper.insertOrderItems(List.of(orderItem)) != 1)
            throw new BaseException(ErrorCode.ORDER_ITEMS_CREATE_FAILED);
    }


    /**
     * 拼团加入（团员下单）
     * @param instanceId
     * @param grouponJoinDTO
     * @return
     */
    @Override
    @Transactional
    public GrouponJoinVO joinGroupon(Long instanceId, GrouponJoinDTO grouponJoinDTO, Long userId) {
        LocalDateTime now = LocalDateTime.now();
        // 校验该拼团活动是否存在
        GrouponInstance grouponInstance = grouponMapper.selectGrouponInstanceById(instanceId);
        if (grouponInstance == null) throw new BaseException(ErrorCode.GROUPON_INSTANCE_NOT_EXIST);
        GrouponDefine define = grouponMapper.selectGrouponDefineById(grouponInstance.getDefineId());
        if (define == null) {
            throw new BaseException(ErrorCode.GROUPON_DEFINE_NOT_EXIST);
        }
        if (grouponInstance.getExpireAt().isBefore(now))
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_EXPIRED);
        if (grouponInstance.getStatus() != 0)
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_STATUS_FALSE);
        if (grouponInstance.getCurrentCount() >= grouponInstance.getTargetCount())
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_COUNT_ENOUGH);

        // 用户只能占用一个拼团事务中的一个名额
        // 通过拼团实例跟用户id查询订单，判断用户是否已经占用该拼团事务的名额
        if (grouponMapper.selectOrderByUserIdAndInstanceId(userId, instanceId) != null)
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_USING);
        List<OrderItemDTO> list = new ArrayList<>();
        list.add(OrderItemDTO.builder()
                .skuId(define.getSkuId())
                .quantity(grouponJoinDTO.getQuantity())
                .build());
        int lock = skuMapper.lockStock(list);
        if (lock == 0) throw new BaseException(ErrorCode.SKU_NOT_ENOUGH);
        // 团员插入订单表（未支付，暂不占拼团名额）
        Long addressId = grouponJoinDTO.getAddressId();
        Integer quantity = grouponJoinDTO.getQuantity();
        Order order = insertOrder(userId, define, addressId, quantity, grouponInstance);
        insertOrderItem(order, define, quantity);
        // 未支付不占名额：支付成功后再增加拼团人数、判断是否成团
        GrouponJoinVO grouponJoinVO = new GrouponJoinVO();
        grouponJoinVO.setTargetCount(grouponInstance.getTargetCount());
        grouponJoinVO.setGroupStatus(grouponInstance.getStatus());
        grouponJoinVO.setCurrentCount(grouponInstance.getCurrentCount());
        grouponJoinVO.setInstanceId(instanceId);
        grouponJoinVO.setOrderNo(order.getOrderNo());
        return grouponJoinVO;
    }

    /**
     * 乐观锁防超员
     * @param instanceId
     * @return
     */
    public boolean updateGrouponInstanceCurrentCount(Long instanceId) {
        int rows = grouponMapper.addGrouponInstanceCurrentCount(instanceId);
        // 影响行数>0 表示参团成功
        return rows > 0;
    }



    /**
     * 团长取消拼团
     * @param dto
     */
    @Override
    @Transactional
    public void cancelGrouponByLeader(GrouponCancelDTO dto, Long userId) {
        // 团长取消拼团
        // 验证当前用户的id是否为团长id，且拼团状态是否为进行中， 且拼团名额小于成团人数
        Long instanceId = dto.getInstanceId();
        GrouponInstance instance = grouponMapper.selectGrouponInstanceById(instanceId);
        if (instance == null) throw new BaseException(ErrorCode.GROUPON_INSTANCE_NOT_EXIST);
        if (!instance.getLeaderUserId().equals(userId))
            throw new BaseException(ErrorCode.FORBIDDEN, "仅团长可以取消拼团");
        if (instance.getStatus() != 0)
            throw new BaseException(ErrorCode.GROUPON_INSTANCE_STATUS_FALSE);
        grouponExpireService.cancelInstance(instanceId);
    }

    /**
     * 团员取消拼团
     * @param dto
     */
    @Override
    @Transactional
    public void cancelGroupon(GrouponCancelDTO dto, Long userId) {
        Long instanceId = dto.getInstanceId();
        GrouponInstance instance = grouponMapper.selectGrouponInstanceById(instanceId);
        if (instance == null) throw new BaseException(ErrorCode.GROUPON_INSTANCE_NOT_EXIST);
        if (instance.getStatus() != 0) throw new BaseException(ErrorCode.GROUPON_INSTANCE_STATUS_FALSE);
        if (instance.getExpireAt().isBefore(LocalDateTime.now())) throw new BaseException(ErrorCode.GROUPON_INSTANCE_EXPIRED);
        if (instance.getCurrentCount().equals(instance.getTargetCount())) throw new BaseException(ErrorCode.GROUPON_INSTANCE_SUCCESS);
        // 只有支付成功（待成团）的订单才真正占用过名额；未支付订单不占名额
        List<Order> paidOrders = orderMapper.selectOrderByInstanceIdAndUserIdAndStatus(instanceId, userId, 6);
        Order paidOrder = paidOrders.isEmpty() ? null : paidOrders.get(0);
        if (paidOrder == null) {
            List<Order> payingOrders = orderMapper.selectOrderByInstanceIdAndUserIdAndStatus(instanceId, userId, 1);
            paidOrder = payingOrders.isEmpty() ? null : payingOrders.get(0);
        }
        if (paidOrder != null) {
            if (grouponMapper.reduceGrouponInstanceCurrentCount(instanceId) != 1) {
                throw new BaseException(ErrorCode.GROUPON_INSTANCE_COUNT_REDUCE_FAILED);
            }
            paymentMapper.refundByOrderId(paidOrder.getId());
            balanceService.add(userId, paidOrder.getPayableAmount(),
                    BalanceService.TYPE_GROUPON_REFUND, BalanceService.BIZ_GROUPON,
                    instanceId, "退出拼团退款");
        }
        // 通过拼团实例id找到该拼团实例下的当前用户id的订单并修改订单状态，并取出订单id
        if (orderMapper.updateOrderStatusAndCancelTypeByInstanceIdAndUserId(instanceId, userId, 4, 3) != 1)
            throw new BaseException(ErrorCode.ORDER_STATUS_UPDATE_FAILED);
        List<Long> orderIds = orderMapper.selectOrderIdsByInstanceIdAndUserId(instanceId, userId);
        // 释放预占库存，通过订单id去找到订单明细表中对应的下单的商品数量
        Integer quantity = orderMapper.selectQuantityByOrderIds(orderIds);
        // 通过拼团实例id找到拼团活动define，找到skuId,然后到sku表进行预占库存的释放
        Long skuId = grouponMapper.selectGrouponDefineById(instance.getDefineId()).getSkuId();
        if (paidOrder != null) {
            if (skuMapper.restoreStock(skuId, quantity) != 1) {
                throw new BaseException(ErrorCode.SKU_STOCK_RESTORE_FAILED);
            }
        } else if (skuMapper.releaseLockStock(skuId, quantity) != 1) {
            throw new BaseException(ErrorCode.SKU_STOCK_RELEASE_FAILED);
        }
    }

    // 涉及表：groupon_instance, user, spu, groupon_define, orders
    /**
     * 获取我的拼团实例列表
     * @return
     */
    @Override
    public PageResult<GrouponInstanceVO> getGrouponInstanceList(Integer pageNum, Integer pageSize, Long userId) {
        PageHelper.startPage(pageNum, pageSize);
        // ===== 1. 只对「我的实例集合」分页 =====
        List<InstanceRef> refs = grouponMapper.selectMyGrouponRefs(userId);
        PageInfo<InstanceRef> pageInfo = new PageInfo<>(refs);
        if (refs.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        //2. 批量补查 5 张表=====
        // groupon_instance
        List<Long> instanceIds = SafeCollectors.distinctValues(refs, InstanceRef::getInstanceId);
        List<GrouponInstance> instances = grouponMapper.selectGrouponInstanceByIds(instanceIds);
        Map<Long, GrouponInstance> instanceMap = SafeCollectors.toMap(instances, GrouponInstance::getId);
        // groupon_define
        List<Long> defineIds = SafeCollectors.distinctValues(instances, GrouponInstance::getDefineId);
        Map<Long, GrouponDefine> defineMap = defineIds.isEmpty()
                ? Collections.emptyMap()
                : SafeCollectors.toMap(grouponMapper.selectGrouponDefineByIds(defineIds), GrouponDefine::getId);
        // spu
        List<Long> spuIds = SafeCollectors.distinctValues(defineMap.values(), GrouponDefine::getSpuId);
        Map<Long, Spu> spuMap = spuIds.isEmpty()
                ? Collections.emptyMap()
                : SafeCollectors.toMap(spuMapper.selectSpuByIds(spuIds), Spu::getId);
        // user
        List<Long> leaderUserIds = SafeCollectors.distinctValues(instances, GrouponInstance::getLeaderUserId);
        Map<Long, User> userMap = leaderUserIds.isEmpty()
                ? Collections.emptyMap()
                : SafeCollectors.toMap(userMapper.selectUserByIds(leaderUserIds), User::getId);
        // orders
//        一次把「团长订单」和「我自己的订单」都捞出来
        List<Order> orders = orderMapper.selectOrderByInstanceIdsAndUserIds(instanceIds, userId, leaderUserIds);
        Map<Long, Map<Long, Order>> orderMap = orders.stream()
                .collect(Collectors.groupingBy(Order::getGrouponInstanceId,
                        Collectors.toMap(Order::getUserId, order -> order, (o1, o2) -> o1)));
        // 组装List<GrouponInstanceVO>
        List<GrouponInstanceVO> voList = refs.stream().map(ref -> {
            GrouponInstance grouponInstance = instanceMap.get(ref.getInstanceId());
            if (grouponInstance == null) return null;
            GrouponInstanceVO vo = new GrouponInstanceVO();
            vo.setInstanceId(grouponInstance.getId());
            vo.setDefineId(grouponInstance.getDefineId());
            vo.setLeaderUserId(grouponInstance.getLeaderUserId());
            vo.setCurrentCount(grouponInstance.getCurrentCount());
            vo.setTargetCount(grouponInstance.getTargetCount());
            vo.setStatus(grouponInstance.getStatus());
            vo.setExpireAt(grouponInstance.getExpireAt());
            vo.setRole(ref.getRole());
            GrouponDefine define = defineMap.get(grouponInstance.getDefineId());
            if (define != null) {
                vo.setGroupPrice(define.getGroupPrice() != null ? define.getGroupPrice() : null);
                Spu spu = spuMap.get(define.getSpuId());
                if (spu != null) vo.setSpuTitle(spu.getTitle());
            }
            // 团长
            User leaderUser = userMap.get(grouponInstance.getLeaderUserId());
            if (leaderUser != null) {
                vo.setLeaderNickname(leaderUser.getNickname());
            }
            Map<Long, Order> instOrders = orderMap.getOrDefault(grouponInstance.getId(), Collections.emptyMap());
            Long targetUserId = (ref.getRole() == 1) ? grouponInstance.getLeaderUserId() : userId;
            Order targetOrder = instOrders.get(targetUserId);
            if (targetOrder != null) {
                vo.setOrderId(targetOrder.getId());
                vo.setOrderNo(targetOrder.getOrderNo());
            }
            // remainCount
            if (vo.getTargetCount() != null && vo.getCurrentCount() != null) {
                vo.setRemainCount(Math.max(0, vo.getTargetCount() - vo.getCurrentCount()));
            }
            return vo;
        }).filter(Objects::nonNull).collect(Collectors.toList());
        return PageResult.of(pageInfo, voList);
    }

    /**
     * 商品进行中的拼团（凑人页）
     * @param spuId
     * @param pageNum
     * @param pageSize
     * @return
     */
    @Override
    public PageResult<GrouponInstanceVO> getGrouponInstanceInSpu(Long spuId, Integer pageNum,
                                                                 Integer pageSize, Long userId) {
        // 通过spuId查询拼团活动id，defineId
        List<GrouponDefine> defines = grouponMapper.selectGrouponDefineListBySpuId(spuId);
        if (defines.isEmpty()) {
            return PageResult.empty(new PageInfo());
        }
        // 只取当前正在进行的活动，避免取到已结束的历史活动
        LocalDateTime now = LocalDateTime.now();
        GrouponDefine define = defines.stream()
                .filter(d -> Integer.valueOf(1).equals(d.getStatus()))
                .filter(d -> d.getStartTime() != null && d.getEndTime() != null)
                .filter(d -> !d.getStartTime().isAfter(now) && !d.getEndTime().isBefore(now))
                .findFirst()
                .orElse(null);
        if (define == null) {
            return PageResult.empty(new PageInfo());
        }
        Long id = define.getId();
        BigDecimal groupPrice = define.getGroupPrice().setScale(2, RoundingMode.HALF_UP);
        // 通过defineId查询拼团实例列表instanceIds
        PageHelper.startPage(pageNum, pageSize);
        List<Long> instanceIds = grouponMapper.selectGrouponInstanceByDefineId(id);
        PageInfo<Long> pageInfo = new PageInfo<>(instanceIds);
        if (instanceIds.isEmpty()) {
            return PageResult.empty(pageInfo);
        }
        // groupon_instance
        List<GrouponInstance> instances = grouponMapper.selectGrouponInstanceByIds(instanceIds);
        Map<Long, GrouponInstance> instanceMap = SafeCollectors.toMap(instances, GrouponInstance::getId);
        // user
        List<Long> leaderUserIds = SafeCollectors.distinctValues(instances, GrouponInstance::getLeaderUserId);
        Map<Long, User> userMap = leaderUserIds.isEmpty()
                ? Collections.emptyMap()
                : SafeCollectors.toMap(userMapper.selectUserByIds(leaderUserIds), User::getId);
        // 组装List<GrouponInstanceVO>
        List<GrouponInstanceVO> voList = instanceIds.stream().map(instanceId -> {
            GrouponInstance grouponInstance = instanceMap.get(instanceId);
            if (grouponInstance == null) return null;
            GrouponInstanceVO vo = new GrouponInstanceVO();
            vo.setInstanceId(grouponInstance.getId());
            vo.setDefineId(grouponInstance.getDefineId());
            vo.setLeaderUserId(grouponInstance.getLeaderUserId());
            vo.setCurrentCount(grouponInstance.getCurrentCount());
            vo.setTargetCount(grouponInstance.getTargetCount());
            vo.setStatus(grouponInstance.getStatus());
            vo.setExpireAt(grouponInstance.getExpireAt());
            vo.setGroupPrice(groupPrice);
            Spu spu = spuMapper.getSpuById(spuId);
            if (spu != null) vo.setSpuTitle(spu.getTitle());
            // 团长
            User leaderUser = userMap.get(grouponInstance.getLeaderUserId());
            if (leaderUser != null) {
                vo.setLeaderNickname(leaderUser.getNickname());
                Long leaderUserId = leaderUser.getId();
                List<Order> orders = orderMapper.selectOrderByInstanceIdAndUserIdAndStatus(instanceId, leaderUserId, 1);
                if (!orders.isEmpty()) {
                    vo.setOrderNo(orders.getFirst().getOrderNo());
                }
                if (leaderUserId.equals(userId)) {
                    vo.setRole(1);
                } else {
                    // 两种可能 1.参与者， 2.未参与（只要下过单即视为已参与，未支付也算）
                    boolean joined = grouponMapper.selectOrderByUserIdAndInstanceId(userId, instanceId) != null;
                    vo.setRole(joined ? 2 : 3);
                }
            }
            // remainCount
            if (vo.getTargetCount() != null && vo.getCurrentCount() != null) {
                vo.setRemainCount(Math.max(0, vo.getTargetCount() - vo.getCurrentCount()));
            }
            return vo;
        }).filter(Objects::nonNull).collect(Collectors.toList());
        return PageResult.of(pageInfo, voList);

    }

    /**
     * 获取拼团详情（成员列表）
     * @param instanceId
     * @return
     */
    @Override
    public GrouponInstanceVO getGrouponInstanceDetail(Long instanceId, Long userId) {
        GrouponInstanceVO vo = new GrouponInstanceVO();
        GrouponInstance instance = grouponMapper.selectGrouponInstanceById(instanceId);
        Long leaderUserId = instance.getLeaderUserId();
        BeanUtils.copyProperties(instance, vo);
        User user = userMapper.selectById(leaderUserId);
        vo.setLeaderNickname(user.getNickname());
        GrouponDefine define = grouponMapper.selectGrouponDefineById(instance.getDefineId());
        Spu spuById = spuMapper.getSpuById(define.getSpuId());
        vo.setSpuTitle(spuById.getTitle());
        vo.setGroupPrice(define.getGroupPrice().setScale(2, RoundingMode.HALF_UP));
        List<Order> orders = orderMapper.selectOrderByInstanceIdAndUserIdAndStatus(instanceId, leaderUserId, 1);
        if (!orders.isEmpty()) {
            vo.setOrderNo(orders.getFirst().getOrderNo());
        }
        if (leaderUserId.equals(userId)) {
            vo.setRole(1);
        } else {
            // 两种可能 1.参与者， 2.未参与（只要下过单即视为已参与，未支付也算）
            boolean joined = grouponMapper.selectOrderByUserIdAndInstanceId(userId, instanceId) != null;
            vo.setRole(joined ? 2 : 3);
        }
        return vo;
    }


}
