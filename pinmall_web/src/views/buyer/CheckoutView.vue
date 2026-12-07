<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCart } from '@/api/cart'
import { getAddresses, addAddress } from '@/api/address'
import { getCouponOptions } from '@/api/coupon'
import { previewOrder, createOrder, payOrders } from '@/api/order'
import { getMyBalance } from '@/api/user'

const router = useRouter()

const loading = ref(true)
const submitting = ref(false)
const paying = ref(false)
const cartGroups = ref([])
const addresses = ref([])
const selectedAddressId = ref(null)
const preview = ref(null)
const step = ref('confirm')
const createdBatch = ref(null)
const payments = ref([])
const remainingSeconds = ref(0)
const brokenImages = ref(new Set())
const balance = ref(0)
let countdownTimer = null

const couponOptions = ref([])
const selectedUserCouponId = ref(null)
const couponDialogVisible = ref(false)
const couponLoading = ref(false)

const addressDialogVisible = ref(false)
const addressFormRef = ref()
const savingAddress = ref(false)
const addressForm = reactive({
  receiverName: '',
  receiverPhone: '',
  province: '',
  city: '',
  district: '',
  detail: '',
  isDefault: true
})

const addressRules = {
  receiverName: [
    { required: true, message: '请输入收件人名称', trigger: 'blur' },
    { pattern: /^\S+$/, message: '收件人名称不能包含空格', trigger: 'blur' },
    { min: 1, max: 10, message: '收件人名称长度为 1~10 位', trigger: 'blur' }
  ],
  receiverPhone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  province: [
    { required: true, message: '请输入省份', trigger: 'blur' },
    { pattern: /^\S+$/, message: '省份不能包含空格', trigger: 'blur' }
  ],
  city: [
    { required: true, message: '请输入城市', trigger: 'blur' },
    { pattern: /^\S+$/, message: '城市不能包含空格', trigger: 'blur' }
  ],
  district: [
    { required: true, message: '请输入区县', trigger: 'blur' },
    { pattern: /^\S+$/, message: '区县不能包含空格', trigger: 'blur' }
  ],
  detail: [
    { required: true, message: '请输入详细地址', trigger: 'blur' },
    { pattern: /^\S+$/, message: '详细地址不能包含空格', trigger: 'blur' }
  ]
}

const stepIndex = computed(() => {
  if (step.value === 'success') return 3
  if (step.value === 'pay') return 1
  return 0
})

const selectedGroups = computed(() => {
  const merged = new Map()
  for (const group of cartGroups.value) {
    const items = (group.items || []).filter((item) => item.selected)
    if (!items.length) continue
    const key = group.merchantId ?? group.shopName ?? 'shop'
    if (!merged.has(key)) {
      merged.set(key, {
        merchantId: group.merchantId,
        shopName: group.shopName,
        items: []
      })
    }
    merged.get(key).items.push(...items)
  }
  return [...merged.values()]
})

const cartItems = computed(() => selectedGroups.value.flatMap((group) => group.items))

const totalQuantity = computed(() =>
  cartItems.value.reduce((sum, item) => sum + item.quantity, 0)
)

const fallbackTotal = computed(() =>
  cartItems.value.reduce((sum, item) => sum + Number(item.price || 0) * item.quantity, 0)
)

const goodsAmount = computed(
  () => preview.value?.totalAmount ?? fallbackTotal.value.toFixed(2)
)

const discountAmount = computed(() => Number(preview.value?.discountAmount || 0))

const shippingFee = computed(() => Number(preview.value?.shippingFee || 0))

const payableAmount = computed(
  () => preview.value?.payableAmount ?? fallbackTotal.value.toFixed(2)
)

const createdOrders = computed(() => createdBatch.value?.orders || [])

const paidOrders = computed(() =>
  payments.value.map((pay) => ({
    ...pay,
    order: createdOrders.value.find((order) => order.orderId === pay.orderId)
  }))
)

const totalPaidAmount = computed(() =>
  payments.value
    .reduce((sum, pay) => sum + Number(pay.paidAmount || 0), 0)
    .toFixed(2)
)

const selectedAddress = computed(
  () => addresses.value.find((addr) => addr.id === selectedAddressId.value) || null
)

// 优惠券不支持跨店铺使用
const couponSelectable = computed(() => selectedGroups.value.length <= 1)

const selectedCoupon = computed(
  () =>
    couponOptions.value.find((item) => item.userCouponId === selectedUserCouponId.value) ||
    null
)

const countdownText = computed(() => {
  const minutes = String(Math.floor(remainingSeconds.value / 60)).padStart(2, '0')
  const seconds = String(remainingSeconds.value % 60).padStart(2, '0')
  return `${minutes}:${seconds}`
})

const balanceText = computed(() => Number(balance.value || 0).toFixed(2))

const balanceNotEnough = computed(
  () => Number(balance.value || 0) < Number(createdBatch.value?.totalPayableAmount || 0)
)

async function fetchBalance() {
  try {
    balance.value = await getMyBalance()
  } catch (e) {
    // 余额获取失败不阻塞结算流程
  }
}

function formatSpecs(specs) {
  if (!specs) return '默认规格'
  try {
    const parsed = JSON.parse(specs)
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      return Object.entries(parsed)
        .map(([key, value]) => `${key}: ${value}`)
        .join(' / ')
    }
  } catch (e) {
    // 非 JSON 时原样展示
  }
  return specs
}

function subtotal(item) {
  return (Number(item.price || 0) * item.quantity).toFixed(2)
}

function markBroken(id) {
  brokenImages.value.add(id)
}

async function init() {
  loading.value = true
  try {
    const [cart, addressList] = await Promise.all([
      getCart().catch(() => null),
      getAddresses().catch(() => [])
    ])
    cartGroups.value = cart?.groups || []
    addresses.value = addressList || []
    const defaultAddress =
      addresses.value.find((addr) => addr.isDefault) || addresses.value[0] || null
    selectedAddressId.value = defaultAddress?.id ?? null
    await refreshPreview()
    await loadCouponOptions()
    await fetchBalance()
  } catch (e) {
    cartGroups.value = []
    addresses.value = []
  } finally {
    loading.value = false
  }
}

async function refreshPreview() {
  if (!cartItems.value.length) {
    preview.value = null
    return
  }
  try {
    preview.value = await previewOrder({
      items: cartItems.value.map((item) => ({
        skuId: item.skuId,
        quantity: item.quantity
      })),
      userCouponId: selectedUserCouponId.value
    })
  } catch (e) {
    preview.value = null
  }
}

async function loadCouponOptions() {
  if (!couponSelectable.value) {
    couponOptions.value = []
    selectedUserCouponId.value = null
    return
  }
  const amount = Number(goodsAmount.value) || 0
  if (amount <= 0) {
    couponOptions.value = []
    return
  }
  couponLoading.value = true
  try {
    couponOptions.value = (await getCouponOptions(amount.toFixed(2))) || []
    if (
      selectedUserCouponId.value &&
      !couponOptions.value.some((item) => item.userCouponId === selectedUserCouponId.value)
    ) {
      selectedUserCouponId.value = null
    }
  } catch (e) {
    couponOptions.value = []
  } finally {
    couponLoading.value = false
  }
}

function couponLabel(coupon) {
  if (coupon.type === 2) {
    const rate = Number(coupon.discountRate)
    return `${Number.isFinite(rate) ? (rate * 10).toFixed(1) : '-'}折`
  }
  return `减 ¥${coupon.discountAmount}`
}

function couponConditionText(coupon) {
  const amount = Number(coupon.conditionAmount)
  return amount > 0 ? `满 ¥${coupon.conditionAmount} 可用` : '无门槛'
}

async function chooseCoupon(userCouponId) {
  selectedUserCouponId.value = userCouponId
  couponDialogVisible.value = false
  await refreshPreview()
}

function openAddressDialog() {
  Object.assign(addressForm, {
    receiverName: '',
    receiverPhone: '',
    province: '',
    city: '',
    district: '',
    detail: '',
    isDefault: addresses.value.length === 0
  })
  addressDialogVisible.value = true
  nextTick(() => addressFormRef.value?.clearValidate())
}

async function handleSaveAddress() {
  const valid = await addressFormRef.value.validate().catch(() => false)
  if (!valid) return

  savingAddress.value = true
  try {
    await addAddress({ ...addressForm })
    addressDialogVisible.value = false
    ElMessage.success('地址已添加')
    addresses.value = await getAddresses()
    const matched = addresses.value.find(
      (addr) =>
        addr.receiverName === addressForm.receiverName &&
        addr.receiverPhone === addressForm.receiverPhone &&
        addr.detail === addressForm.detail
    )
    selectedAddressId.value =
      matched?.id ??
      addresses.value.find((addr) => addr.isDefault)?.id ??
      addresses.value[0]?.id ??
      null
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    savingAddress.value = false
  }
}

function startCountdown(expireTime) {
  stopCountdown()
  const expireAt = expireTime
    ? new Date(expireTime).getTime()
    : Date.now() + 15 * 60 * 1000
  const tick = () => {
    remainingSeconds.value = Math.max(
      0,
      Math.floor((expireAt - Date.now()) / 1000)
    )
    if (remainingSeconds.value <= 0) {
      stopCountdown()
    }
  }
  tick()
  countdownTimer = setInterval(tick, 1000)
}

function stopCountdown() {
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
}

async function handleSubmit() {
  if (!selectedAddress.value) {
    ElMessage.warning('请先选择收货地址')
    return
  }
  submitting.value = true
  try {
    const result = await createOrder({
      addressId: selectedAddressId.value,
      items: cartItems.value.map((item) => ({
        skuId: item.skuId,
        quantity: item.quantity
      })),
      userCouponId: selectedUserCouponId.value
    })
    createdBatch.value = result
    step.value = 'pay'
    startCountdown(result?.orders?.[0]?.payExpireTime)
    ElMessage.success(`已生成 ${result?.orders?.length || 1} 个订单，请完成支付`)
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function handlePay() {
  if (remainingSeconds.value <= 0) {
    ElMessage.warning('订单支付已超时')
    return
  }
  if (!createdOrders.value.length) {
    ElMessage.warning('订单信息有误，请重新提交')
    return
  }
  if (balanceNotEnough.value) {
    ElMessage.warning('账户余额不足，请先到个人中心修改余额')
    return
  }
  paying.value = true
  try {
    const result = await payOrders({
      orderIds: createdOrders.value.map((order) => order.orderId)
    })
    payments.value = result?.payments || []
    stopCountdown()
    step.value = 'success'
    ElMessage.success('支付成功')
    await fetchBalance()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    paying.value = false
  }
}

onBeforeUnmount(stopCountdown)

init()
</script>

<template>
  <div class="checkout-page">
    <el-breadcrumb separator="/" class="breadcrumb">
      <el-breadcrumb-item :to="{ path: '/cart' }">购物车</el-breadcrumb-item>
      <el-breadcrumb-item>确认订单</el-breadcrumb-item>
    </el-breadcrumb>

    <el-steps :active="stepIndex" align-center finish-status="success" class="steps">
      <el-step title="确认订单" />
      <el-step title="支付订单" />
      <el-step title="完成" />
    </el-steps>

    <div v-if="loading" class="panel loading-panel">
      <div class="sk sk-line w40" />
      <div class="sk sk-block" />
      <div class="sk sk-line w60" />
      <div class="sk sk-block" />
    </div>

    <template v-else-if="step === 'confirm'">
      <template v-if="cartItems.length">
        <div class="panel section-card">
          <div class="section-head">
            收货地址
            <button type="button" class="link-btn" @click="openAddressDialog">
              + 新增地址
            </button>
          </div>

          <div v-if="addresses.length" class="address-grid">
            <button
              v-for="addr in addresses"
              :key="addr.id"
              type="button"
              class="address-card"
              :class="{ active: addr.id === selectedAddressId }"
              @click="selectedAddressId = addr.id"
            >
              <div class="address-top">
                <span class="address-name">{{ addr.receiverName }}</span>
                <span class="address-phone">{{ addr.receiverPhone }}</span>
                <span v-if="addr.isDefault" class="default-tag">默认</span>
                <span v-if="addr.id === selectedAddressId" class="checked-dot">✓</span>
              </div>
              <p class="address-detail">
                {{ addr.province }}{{ addr.city }}{{ addr.district }} {{ addr.detail }}
              </p>
            </button>
          </div>

          <div v-else class="address-empty">
            <span>还没有收货地址，请先新增一个</span>
            <el-button type="danger" plain round size="small" @click="openAddressDialog">
              新增地址
            </el-button>
          </div>
        </div>

        <div class="panel section-card">
          <div class="section-head">商品清单</div>
          <div
            v-for="group in selectedGroups"
            :key="group.merchantId ?? group.shopName"
            class="checkout-group"
          >
            <div class="shop-name">
              <span class="shop-badge">店</span>
              {{ group.shopName || '店铺' }}
            </div>
            <div v-for="item in group.items" :key="item.id" class="checkout-item">
              <div class="item-thumb">
                <img
                  v-if="item.image && !brokenImages.has(item.id)"
                  :src="item.image"
                  :alt="item.title"
                  @error="markBroken(item.id)"
                />
                <span v-else class="thumb-empty">暂无图片</span>
              </div>
              <div class="item-info">
                <span class="item-title">{{ item.title }}</span>
                <span class="item-specs">{{ formatSpecs(item.specs) }}</span>
              </div>
              <span class="item-price">¥{{ item.price }}</span>
              <span class="item-qty">× {{ item.quantity }}</span>
              <span class="item-amount">¥{{ subtotal(item) }}</span>
            </div>
          </div>
        </div>

        <div class="panel section-card">
          <div class="section-head">金额明细</div>
          <div class="amount-row">
            <span>商品金额</span>
            <span>¥{{ goodsAmount }}</span>
          </div>
          <div class="amount-row coupon-row">
            <span>优惠券</span>
            <button
              type="button"
              class="coupon-select"
              :disabled="!couponSelectable"
              @click="couponDialogVisible = true"
            >
              <template v-if="!couponSelectable">多店铺订单不可使用优惠券</template>
              <template v-else-if="selectedCoupon">{{ selectedCoupon.title }}</template>
              <template v-else>
                {{ couponOptions.length ? `${couponOptions.length} 张可用` : '暂无可用券' }}
              </template>
              <span v-if="couponSelectable" class="coupon-arrow">›</span>
            </button>
          </div>
          <div class="amount-row">
            <span>优惠金额</span>
            <span class="discount">- ¥{{ discountAmount.toFixed(2) }}</span>
          </div>
          <div class="amount-row">
            <span>运费</span>
            <span :class="{ discount: shippingFee <= 0 }">
              {{ shippingFee > 0 ? `+ ¥${shippingFee.toFixed(2)}` : '包邮' }}
            </span>
          </div>
          <div class="amount-row total">
            <span>应付金额</span>
            <span class="payable"><i>¥</i>{{ payableAmount }}</span>
          </div>
        </div>

        <div class="submit-bar">
          <div class="submit-left">
            <span class="submit-count">共 {{ totalQuantity }} 件商品</span>
            <button type="button" class="back-cart" @click="router.push('/cart')">
              返回购物车
            </button>
          </div>
          <div class="submit-right">
            <span class="submit-label">应付</span>
            <span class="submit-amount"><i>¥</i>{{ payableAmount }}</span>
            <button
              type="button"
              class="submit-btn"
              :disabled="submitting || !selectedAddress"
              @click="handleSubmit"
            >
              {{ submitting ? '提交中…' : '提交订单' }}
            </button>
          </div>
        </div>
      </template>

      <div v-else class="panel empty-panel">
        <el-empty description="没有待结算的商品">
          <router-link to="/cart">
            <el-button type="danger" round>返回购物车</el-button>
          </router-link>
        </el-empty>
      </div>
    </template>

    <div v-else-if="step === 'pay'" class="panel pay-panel">      <div class="pay-icon">¥</div>
      <h2>订单提交成功</h2>
      <p class="pay-tip">
        请在 <span class="countdown">{{ countdownText }}</span> 内完成支付，超时订单将自动关闭
      </p>
      <div class="pay-amount"><i>¥</i>{{ createdBatch?.totalPayableAmount }}</div>
      <p class="pay-meta">
        本次共 {{ createdOrders.length }} 个订单（按店铺拆分），可一次付清
      </p>
      <p class="pay-balance">
        账户余额：¥{{ balanceText }}
        <span v-if="balanceNotEnough" class="balance-warn">
          余额不足，请先到个人中心修改余额
        </span>
      </p>
      <div class="pay-order-list">
        <div
          v-for="(order, index) in createdOrders"
          :key="order.orderId"
          class="pay-order-row"
        >
          <span class="pay-order-index">订单 {{ index + 1 }}</span>
          <span class="pay-order-no">{{ order.orderNo }}</span>
          <span class="pay-order-amount">¥{{ order.payableAmount }}</span>
        </div>
      </div>
      <div class="pay-actions">
        <button
          type="button"
          class="submit-btn"
          :disabled="paying || remainingSeconds <= 0 || balanceNotEnough"
          @click="handlePay"
        >
          {{ paying ? '支付中…' : '余额支付' }}
        </button>
        <button type="button" class="ghost-btn" @click="router.push('/')">
          稍后支付
        </button>
      </div>
    </div>

    <div v-else class="panel success-panel">
      <div class="success-icon">✓</div>
      <h2>支付成功</h2>
      <p class="success-amount"><i>¥</i>{{ totalPaidAmount }}</p>
      <p class="success-meta">已支付 {{ payments.length }} 个订单</p>
      <div class="pay-order-list">
        <div
          v-for="(item, index) in paidOrders"
          :key="item.paymentId"
          class="pay-order-row success-row"
        >
          <div class="pay-order-line">
            <span class="pay-order-index">订单 {{ index + 1 }}</span>
            <span class="pay-order-no">{{ item.order?.orderNo }}</span>
            <span class="pay-order-amount">¥{{ item.paidAmount }}</span>
          </div>
          <div class="pay-order-sub">支付单号：{{ item.paymentNo }}</div>
        </div>
      </div>
      <div class="pay-actions">
        <button type="button" class="submit-btn" @click="router.push('/products')">
          继续购物
        </button>
        <button type="button" class="ghost-btn" @click="router.push('/orders')">
          查看订单
        </button>
      </div>
    </div>

    <el-dialog
      v-model="addressDialogVisible"
      title="新增收货地址"
      width="480px"
      append-to-body
    >
      <el-form
        ref="addressFormRef"
        :model="addressForm"
        :rules="addressRules"
        label-position="top"
      >
        <div class="form-grid">
          <el-form-item label="收件人" prop="receiverName">
            <el-input v-model="addressForm.receiverName" maxlength="10" placeholder="请输入收件人" />
          </el-form-item>
          <el-form-item label="手机号" prop="receiverPhone">
            <el-input v-model="addressForm.receiverPhone" maxlength="11" placeholder="请输入手机号" />
          </el-form-item>
        </div>
        <div class="form-grid three">
          <el-form-item label="省份" prop="province">
            <el-input v-model="addressForm.province" placeholder="如：广东省" />
          </el-form-item>
          <el-form-item label="城市" prop="city">
            <el-input v-model="addressForm.city" placeholder="如：深圳市" />
          </el-form-item>
          <el-form-item label="区县" prop="district">
            <el-input v-model="addressForm.district" placeholder="如：南山区" />
          </el-form-item>
        </div>
        <el-form-item label="详细地址" prop="detail">
          <el-input v-model="addressForm.detail" placeholder="街道、门牌号等（不含空格）" />
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="addressForm.isDefault">设为默认地址</el-checkbox>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addressDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingAddress" @click="handleSaveAddress">
          保存
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="couponDialogVisible" title="选择优惠券" width="480px" append-to-body>
      <div v-loading="couponLoading" class="coupon-dialog">
        <button
          type="button"
          class="coupon-option none"
          :class="{ active: !selectedUserCouponId }"
          @click="chooseCoupon(null)"
        >
          不使用优惠券
        </button>

        <button
          v-for="coupon in couponOptions"
          :key="coupon.userCouponId"
          type="button"
          class="coupon-option"
          :class="{ active: selectedUserCouponId === coupon.userCouponId }"
          @click="chooseCoupon(coupon.userCouponId)"
        >
          <span class="option-value">{{ couponLabel(coupon) }}</span>
          <span class="option-main">
            <span class="option-title">{{ coupon.title }}</span>
            <span class="option-condition">{{ couponConditionText(coupon) }}</span>
          </span>
        </button>

        <div v-if="!couponLoading && !couponOptions.length" class="coupon-empty">
          暂无满足当前订单金额的可用券
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.checkout-page {
  width: 100%;
}

.breadcrumb {
  margin-bottom: 16px;
  font-size: 13px;
}

.steps {
  margin-bottom: 20px;
  padding: 18px 12px;
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.steps :deep(.el-step__title) {
  font-size: 13px;
}

.steps :deep(.el-step__head.is-process) {
  color: #e02e24;
  border-color: #e02e24;
}

.steps :deep(.el-step__title.is-process) {
  color: #e02e24;
  font-weight: 600;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.section-card {
  padding: 22px 24px;
  margin-bottom: 16px;
}

.section-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  font-size: 16px;
  font-weight: 600;
  color: #222;
}

.section-head::before {
  content: '';
  width: 4px;
  height: 16px;
  border-radius: 2px;
  background: linear-gradient(180deg, #ff6a3d, #e02e24);
}

.link-btn {
  margin-left: auto;
  border: none;
  background: none;
  padding: 0;
  font-size: 13px;
  color: #e02e24;
  cursor: pointer;
}

.link-btn:hover {
  text-decoration: underline;
}

.address-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 12px;
}

.address-card {
  position: relative;
  text-align: left;
  padding: 14px 16px;
  border: 1px solid #ececec;
  border-radius: 12px;
  background: #fafafa;
  cursor: pointer;
  transition: all 0.2s;
}

.address-card:hover {
  border-color: #ffb3ab;
  background: #fffafa;
}

.address-card.active {
  border-color: #e02e24;
  background: #fff7f5;
  box-shadow: 0 4px 14px rgba(224, 46, 36, 0.1);
}

.address-top {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.address-name {
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.address-phone {
  font-size: 13px;
  color: #777;
}

.default-tag {
  padding: 1px 7px;
  border-radius: 4px;
  background: #fff1f0;
  color: #e02e24;
  font-size: 11px;
}

.checked-dot {
  position: absolute;
  top: 0;
  right: 0;
  width: 22px;
  height: 22px;
  border-radius: 0 11px 0 11px;
  background: #e02e24;
  color: #fff;
  font-size: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.address-detail {
  margin: 8px 0 0;
  font-size: 13px;
  line-height: 1.6;
  color: #777;
  word-break: break-word;
}

.address-empty {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
  border: 1px dashed #ffd0c9;
  border-radius: 12px;
  background: #fffafa;
  color: #909399;
  font-size: 13px;
}

.checkout-group + .checkout-group {
  margin-top: 8px;
  border-top: 1px dashed #f0f0f0;
  padding-top: 8px;
}

.shop-name {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 0;
  font-size: 13px;
  font-weight: 600;
  color: #444;
}

.shop-badge {
  width: 18px;
  height: 18px;
  border-radius: 5px;
  background: #fff1f0;
  color: #e02e24;
  font-size: 10px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.checkout-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 0;
}

.item-thumb {
  width: 72px;
  height: 72px;
  flex-shrink: 0;
  border-radius: 10px;
  overflow: hidden;
  background: #f7f8fa;
  border: 1px solid #f2f2f2;
}

.item-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.thumb-empty {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
  font-size: 11px;
  background: linear-gradient(135deg, #fafbfc, #f2f3f5);
}

.item-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
}

.item-title {
  max-width: 100%;
  font-size: 14px;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-specs {
  padding: 2px 8px;
  border-radius: 5px;
  background: #f7f8fa;
  color: #909399;
  font-size: 12px;
}

.item-price {
  width: 92px;
  flex-shrink: 0;
  text-align: right;
  font-size: 14px;
  color: #666;
}

.item-qty {
  width: 48px;
  flex-shrink: 0;
  text-align: right;
  font-size: 13px;
  color: #999;
}

.item-amount {
  width: 100px;
  flex-shrink: 0;
  text-align: right;
  font-size: 15px;
  font-weight: 600;
  color: #e02e24;
}

.amount-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 8px 0;
  font-size: 14px;
  color: #666;
}

.amount-row .discount {
  color: #35b26b;
}

.coupon-select {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0;
  border: none;
  background: transparent;
  color: #e02e24;
  font-size: 13px;
  cursor: pointer;
}

.coupon-select:disabled {
  color: #a8abb2;
  cursor: not-allowed;
}

.coupon-arrow {
  font-size: 16px;
  color: #c0c4cc;
}

.coupon-dialog {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 80px;
}

.coupon-option {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid #f0f0f0;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: all 0.2s;
}

.coupon-option:hover {
  border-color: #ffd0c9;
  background: #fff8f6;
}

.coupon-option.active {
  border-color: #e02e24;
  background: #fff5f3;
}

.coupon-option.none {
  justify-content: center;
  font-size: 13px;
  color: #666;
}

.option-value {
  width: 92px;
  flex-shrink: 0;
  font-size: 15px;
  font-weight: 600;
  color: #e02e24;
}

.option-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.option-title {
  font-size: 13px;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.option-condition {
  font-size: 12px;
  color: #a8abb2;
}

.coupon-empty {
  padding: 18px 0;
  text-align: center;
  font-size: 13px;
  color: #a8abb2;
}

.amount-row.total {
  margin-top: 6px;
  padding-top: 14px;
  border-top: 1px dashed #f0f0f0;
  font-weight: 600;
  color: #333;
}

.payable {
  color: #e02e24;
  font-size: 24px;
  font-weight: 700;
}

.payable i {
  font-style: normal;
  font-size: 14px;
  margin-right: 2px;
}

.submit-bar {
  position: sticky;
  bottom: 16px;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 22px;
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(10px);
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 12px 30px rgba(17, 24, 39, 0.1);
}

.submit-left {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 13px;
  color: #999;
}

.back-cart {
  border: none;
  background: none;
  padding: 0;
  font-size: 13px;
  color: #e02e24;
  cursor: pointer;
}

.back-cart:hover {
  text-decoration: underline;
}

.submit-right {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.submit-label {
  font-size: 13px;
  color: #666;
}

.submit-amount {
  color: #e02e24;
  font-size: 26px;
  font-weight: 700;
  line-height: 1;
}

.submit-amount i {
  font-style: normal;
  font-size: 14px;
  font-weight: 600;
  margin-right: 2px;
}

.submit-btn {
  height: 44px;
  padding: 0 34px;
  margin-left: 8px;
  border: none;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: 0 8px 18px rgba(224, 46, 36, 0.26);
  transition: transform 0.2s, box-shadow 0.2s;
}

.submit-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 12px 24px rgba(224, 46, 36, 0.32);
}

.submit-btn:disabled {
  background: #f0b8b3;
  box-shadow: none;
  cursor: not-allowed;
}

.ghost-btn {
  height: 44px;
  padding: 0 30px;
  border: 1px solid #ffd0c9;
  border-radius: 999px;
  background: #fff7f5;
  color: #e02e24;
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s;
}

.ghost-btn:hover {
  background: #fff1f0;
  border-color: #e02e24;
}

/* 支付 / 成功 */
.pay-panel,
.success-panel {
  padding: 48px 24px 42px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.pay-icon,
.success-icon {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #ff7a45, #e02e24);
  box-shadow: 0 12px 26px rgba(224, 46, 36, 0.28);
}

.success-icon {
  background: linear-gradient(135deg, #4ecb8b, #1f9d63);
  box-shadow: 0 12px 26px rgba(31, 157, 99, 0.24);
}

.pay-panel h2,
.success-panel h2 {
  margin: 18px 0 0;
  font-size: 22px;
  color: #222;
}

.pay-tip {
  margin: 12px 0 0;
  font-size: 13px;
  color: #909399;
}

.countdown {
  color: #e02e24;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.pay-amount,
.success-amount {
  margin-top: 20px;
  color: #e02e24;
  font-size: 40px;
  font-weight: 700;
  line-height: 1;
}

.pay-amount i,
.success-amount i {
  font-style: normal;
  font-size: 18px;
  margin-right: 3px;
}

.pay-meta,
.success-meta {
  margin-top: 12px;
  font-size: 13px;
  color: #909399;
}

.pay-balance {
  margin-top: 10px;
  font-size: 13px;
  color: #555;
}

.balance-warn {
  margin-left: 8px;
  color: #e02e24;
}

.pay-order-list {
  width: 100%;
  max-width: 520px;
  margin-top: 18px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.pay-order-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  border-radius: 10px;
  background: #fafbfc;
  border: 1px solid #f2f2f2;
  font-size: 13px;
  color: #666;
}

.pay-order-index {
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: 5px;
  background: #fff1f0;
  color: #e02e24;
  font-size: 11px;
}

.pay-order-no {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #555;
}

.pay-order-amount {
  flex-shrink: 0;
  color: #e02e24;
  font-weight: 600;
}

.success-row {
  flex-direction: column;
  align-items: stretch;
  gap: 6px;
}

.pay-order-line {
  display: flex;
  align-items: center;
  gap: 12px;
}

.pay-order-sub {
  padding-left: 2px;
  font-size: 12px;
  color: #a8abb2;
}

.pay-actions {
  margin-top: 28px;
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  justify-content: center;
}

.pay-actions .submit-btn {
  margin-left: 0;
}

/* 地址弹窗 */
.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 14px;
}

.form-grid.three {
  grid-template-columns: 1fr 1fr 1fr;
}

/* 骨架屏 */
.loading-panel {
  padding: 24px;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 14px;
  border-radius: 7px;
  margin-bottom: 18px;
}

.sk-block {
  height: 110px;
  border-radius: 12px;
  margin-bottom: 18px;
}

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
}

@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

@media (max-width: 768px) {
  .address-grid {
    grid-template-columns: 1fr;
  }

  .checkout-item {
    flex-wrap: wrap;
    gap: 10px;
  }

  .item-info {
    flex-basis: calc(100% - 90px);
  }

  .item-price {
    width: auto;
    margin-left: 86px;
  }

  .submit-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .submit-right {
    justify-content: flex-end;
  }

  .form-grid,
  .form-grid.three {
    grid-template-columns: 1fr;
  }
}
</style>
