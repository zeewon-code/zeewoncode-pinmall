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
    // 优惠券在使用瞬间过期或已使用：清除失效选择并刷新可选券与金额预览
    if (e?.code === 4005 || e?.code === 4007) {
      selectedUserCouponId.value = null
      await loadCouponOptions()
      await refreshPreview()
    }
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
    ElMessage.warning('账户余额不足，请先到个人中心充值余额')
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
    <router-link to="/cart" class="back-link">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="m15 6-6 6 6 6" />
      </svg>
      购物车
    </router-link>

    <header class="page-head">
      <h1>{{ step === 'confirm' ? '确认订单' : step === 'pay' ? '支付订单' : '支付完成' }}</h1>
      <p class="page-subtitle">
        {{ step === 'confirm' ? `共 ${totalQuantity} 件商品` : '请核对订单信息' }}
      </p>
    </header>

    <div class="steps">
      <div
        v-for="(label, index) in ['确认订单', '支付订单', '完成']"
        :key="label"
        class="step"
        :class="{ done: stepIndex > index, active: stepIndex === index }"
      >
        <span class="step-dot">
          <svg v-if="stepIndex > index" viewBox="0 0 24 24" aria-hidden="true">
            <path d="m5 13 4 4L19 7" />
          </svg>
          <template v-else>{{ index + 1 }}</template>
        </span>
        <span class="step-label">{{ label }}</span>
        <span v-if="index < 2" class="step-line" />
      </div>
    </div>

    <div v-if="loading" class="panel loading-panel">
      <div class="sk sk-line w40" />
      <div class="sk sk-block" />
      <div class="sk sk-line w60" />
      <div class="sk sk-block" />
    </div>

    <template v-else-if="step === 'confirm'">
      <template v-if="cartItems.length">
        <section class="panel section-card">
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
                <span v-if="addr.id === selectedAddressId" class="checked-dot">
                  <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
                </span>
              </div>
              <p class="address-detail">
                {{ addr.province }}{{ addr.city }}{{ addr.district }} {{ addr.detail }}
              </p>
            </button>
          </div>

          <div v-else class="address-empty">
            <span>还没有收货地址，请先新增一个</span>
            <button type="button" class="link-btn" @click="openAddressDialog">新增地址</button>
          </div>
        </section>

        <section class="panel section-card">
          <div class="section-head">商品清单</div>
          <div
            v-for="group in selectedGroups"
            :key="group.merchantId ?? group.shopName"
            class="checkout-group"
          >
            <div class="shop-name">{{ group.shopName || '店铺' }}</div>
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
        </section>

        <section class="panel section-card">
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
        </section>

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

    <section v-else-if="step === 'pay'" class="panel result-panel">
      <div class="result-icon">¥</div>
      <h2>订单提交成功</h2>
      <p class="result-tip">
        请在 <span class="countdown">{{ countdownText }}</span> 内完成支付，超时订单将自动关闭
      </p>
      <div class="result-amount"><i>¥</i>{{ createdBatch?.totalPayableAmount }}</div>
      <p class="result-meta">本次共 {{ createdOrders.length }} 个订单（按店铺拆分），可一次付清</p>
      <p class="result-balance">
        账户余额：¥{{ balanceText }}
        <span v-if="balanceNotEnough" class="balance-warn">余额不足，请先到个人中心充值余额</span>
      </p>
      <div class="order-list">
        <div
          v-for="(order, index) in createdOrders"
          :key="order.orderId"
          class="order-row"
        >
          <span class="order-index">订单 {{ index + 1 }}</span>
          <span class="order-no">{{ order.orderNo }}</span>
          <span class="order-amount">¥{{ order.payableAmount }}</span>
        </div>
      </div>
      <div class="result-actions">
        <button
          type="button"
          class="submit-btn"
          :disabled="paying || remainingSeconds <= 0 || balanceNotEnough"
          @click="handlePay"
        >
          {{ paying ? '支付中…' : '余额支付' }}
        </button>
        <button type="button" class="ghost-btn" @click="router.push('/')">稍后支付</button>
      </div>
    </section>

    <section v-else class="panel result-panel">
      <div class="result-icon success">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
      </div>
      <h2>支付成功</h2>
      <div class="result-amount"><i>¥</i>{{ totalPaidAmount }}</div>
      <p class="result-meta">已支付 {{ payments.length }} 个订单</p>
      <div class="order-list">
        <div
          v-for="(item, index) in paidOrders"
          :key="item.paymentId"
          class="order-row paid"
        >
          <div class="order-line">
            <span class="order-index">订单 {{ index + 1 }}</span>
            <span class="order-no">{{ item.order?.orderNo }}</span>
            <span class="order-amount">¥{{ item.paidAmount }}</span>
          </div>
          <div class="order-sub">支付单号：{{ item.paymentNo }}</div>
        </div>
      </div>
      <div class="result-actions">
        <button type="button" class="submit-btn" @click="router.push('/products')">
          继续购物
        </button>
        <button type="button" class="ghost-btn" @click="router.push('/orders')">
          查看订单
        </button>
      </div>
    </section>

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

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 36px;
  margin-bottom: var(--space-2);
  color: var(--color-brand);
  font-size: 15px;
}

.back-link svg {
  width: 20px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.page-head h1 {
  margin: 0;
  font-size: 32px;
  line-height: 1.15;
  font-weight: 700;
  letter-spacing: -0.5px;
  color: var(--color-label);
}

.page-subtitle {
  margin: 6px 0 0;
  font-size: 15px;
  color: var(--color-label-secondary);
}

/* 步骤条 */
.steps {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-top: var(--space-4);
  padding: var(--space-3) var(--space-4);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}

.step {
  position: relative;
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex: 1;
  min-width: 0;
}

.step-dot {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 12px;
  font-weight: 600;
}

.step.done .step-dot,
.step.active .step-dot {
  background: var(--color-brand);
  color: #fff;
}

.step-dot svg {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.6;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.step-label {
  font-size: 13px;
  color: var(--color-label-secondary);
  white-space: nowrap;
}

.step.active .step-label {
  color: var(--color-label);
  font-weight: 600;
}

.step-line {
  flex: 1;
  height: 1px;
  margin: 0 var(--space-1);
  background: var(--color-separator);
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.section-card {
  margin-top: var(--space-4);
  padding: var(--space-5);
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.2px;
  color: var(--color-label);
}

.link-btn {
  padding: 0;
  border: none;
  background: none;
  color: var(--color-brand);
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
}

.address-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
}

.address-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 14px var(--space-4);
  border: 1.5px solid transparent;
  border-radius: 14px;
  background: var(--color-bg);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.address-card:hover {
  background: #e9e9ee;
}

.address-card.active {
  border-color: var(--color-brand);
  background: var(--color-brand-tint);
}

.address-top {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.address-name {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
}

.address-phone {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.default-tag {
  padding: 1px 6px;
  border-radius: 5px;
  background: var(--color-brand);
  color: #fff;
  font-size: 11px;
}

.checked-dot {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  margin-left: auto;
  border-radius: 50%;
  background: var(--color-brand);
  color: #fff;
}

.checked-dot svg {
  width: 13px;
  height: 13px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.6;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.address-detail {
  margin: 0;
  font-size: 13px;
  line-height: 1.5;
  color: var(--color-label-secondary);
}

.address-empty {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-4);
  border-radius: 14px;
  background: var(--color-bg);
  font-size: 14px;
  color: var(--color-label-secondary);
}

.checkout-group + .checkout-group {
  margin-top: var(--space-4);
  padding-top: var(--space-4);
  border-top: 1px solid var(--color-separator);
}

.shop-name {
  margin-bottom: var(--space-3);
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
}

.checkout-item {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) 0;
}

.item-thumb {
  width: 64px;
  height: 64px;
  flex-shrink: 0;
  border-radius: 12px;
  overflow: hidden;
  background: var(--color-bg);
}

.item-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.thumb-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  color: var(--color-label-tertiary);
  font-size: 11px;
  background: #f7f7fa;
}

.item-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.item-title {
  font-size: 14px;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-specs {
  align-self: flex-start;
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 12px;
}

.item-price {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.item-qty {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.item-amount {
  min-width: 76px;
  text-align: right;
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
}

.amount-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: 12px 0;
  font-size: 14px;
  color: var(--color-label);
  border-bottom: 1px solid var(--color-separator);
}

.amount-row:last-of-type {
  border-bottom: none;
}

.amount-row > span:first-child {
  color: var(--color-label-secondary);
}

.coupon-row {
  align-items: center;
}

.coupon-select {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 0;
  border: none;
  background: none;
  color: var(--color-brand);
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
}

.coupon-select:disabled {
  color: var(--color-label-tertiary);
  cursor: not-allowed;
}

.coupon-arrow {
  font-size: 16px;
  line-height: 1;
}

.discount {
  color: #1f9d63;
}

.amount-row.total {
  padding-top: var(--space-4);
  border-top: 1px solid var(--color-separator);
  border-bottom: none;
}

.payable {
  font-size: 24px;
  font-weight: 700;
  color: var(--color-brand);
}

.payable i {
  font-style: normal;
  font-size: 13px;
  margin-right: 2px;
}

.submit-bar {
  position: sticky;
  bottom: 16px;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  margin-top: var(--space-4);
  padding: 14px var(--space-5);
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: saturate(180%) blur(20px);
  -webkit-backdrop-filter: saturate(180%) blur(20px);
  border-radius: var(--radius-card);
  box-shadow: 0 12px 30px rgba(0, 0, 0, 0.08);
}

.submit-left {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}

.submit-count {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.back-cart {
  padding: 0;
  border: none;
  background: none;
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
}

.back-cart:hover {
  color: var(--color-brand);
}

.submit-right {
  display: flex;
  align-items: baseline;
  gap: var(--space-2);
}

.submit-label {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.submit-amount {
  font-size: 24px;
  font-weight: 700;
  color: var(--color-brand);
}

.submit-amount i {
  font-style: normal;
  font-size: 13px;
  margin-right: 2px;
}

.submit-btn {
  height: 44px;
  padding: 0 28px;
  margin-left: var(--space-2);
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  color: #fff;
  font-family: inherit;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out);
}

.submit-btn:hover:not(:disabled) {
  opacity: 0.9;
}

.submit-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.empty-panel {
  margin-top: var(--space-4);
  padding: 48px 0;
}

/* 支付 / 成功 */
.result-panel {
  margin-top: var(--space-4);
  padding: 40px var(--space-5);
  text-align: center;
}

.result-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  margin: 0 auto var(--space-4);
  border-radius: 50%;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-size: 28px;
  font-weight: 700;
}

.result-icon.success {
  background: rgba(52, 199, 89, 0.14);
  color: #34c759;
}

.result-icon svg {
  width: 30px;
  height: 30px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.6;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.result-panel h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: var(--color-label);
}

.result-tip {
  margin: var(--space-2) 0 0;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.countdown {
  font-weight: 700;
  color: var(--color-brand);
  font-variant-numeric: tabular-nums;
}

.result-amount {
  margin-top: var(--space-4);
  font-size: 34px;
  font-weight: 700;
  letter-spacing: -1px;
  color: var(--color-label);
}

.result-amount i {
  font-style: normal;
  font-size: 16px;
  margin-right: 3px;
}

.result-meta {
  margin: var(--space-2) 0 0;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.result-balance {
  margin: var(--space-3) 0 0;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.balance-warn {
  margin-left: var(--space-2);
  color: var(--color-brand);
}

.order-list {
  max-width: 560px;
  margin: var(--space-4) auto 0;
  text-align: left;
}

.order-row {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: 12px 0;
  border-bottom: 1px solid var(--color-separator);
  font-size: 13px;
}

.order-row:last-child {
  border-bottom: none;
}

.order-row.paid {
  flex-direction: column;
  align-items: stretch;
  gap: 4px;
}

.order-line {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}

.order-index {
  color: var(--color-label-secondary);
}

.order-no {
  flex: 1;
  color: var(--color-label);
  font-variant-numeric: tabular-nums;
}

.order-amount {
  font-weight: 600;
  color: var(--color-label);
}

.order-sub {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.result-actions {
  display: flex;
  justify-content: center;
  gap: var(--space-3);
  margin-top: var(--space-5);
}

.result-actions .submit-btn {
  margin-left: 0;
}

.ghost-btn {
  height: 44px;
  padding: 0 24px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-bg);
  color: var(--color-label);
  font-family: inherit;
  font-size: 15px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out);
}

.ghost-btn:hover {
  background: #e9e9ee;
}

/* 弹层 */
:deep(.el-dialog) {
  border-radius: 20px;
}

:deep(.el-dialog__title) {
  font-size: 17px;
  font-weight: 600;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 var(--space-4);
}

.form-grid.three {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

:deep(.el-input__wrapper) {
  border-radius: 10px;
  background: var(--color-bg);
  box-shadow: none;
}

.coupon-dialog {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-height: 80px;
}

.coupon-option {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: 12px var(--space-4);
  border: 1.5px solid transparent;
  border-radius: 14px;
  background: var(--color-bg);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.coupon-option.active {
  border-color: var(--color-brand);
  background: var(--color-brand-tint);
}

.coupon-option.none {
  justify-content: center;
  color: var(--color-label-secondary);
  font-size: 14px;
}

.option-value {
  min-width: 72px;
  font-size: 18px;
  font-weight: 700;
  color: var(--color-brand);
}

.option-main {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.option-title {
  font-size: 14px;
  color: var(--color-label);
}

.option-condition {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.coupon-empty {
  padding: var(--space-5) 0;
  text-align: center;
  font-size: 14px;
  color: var(--color-label-secondary);
}

/* 骨架 */
.loading-panel {
  margin-top: var(--space-4);
  padding: var(--space-5);
}

.sk {
  background: #ececf1;
  border-radius: 8px;
  animation: pulse 1.4s ease-in-out infinite;
}

.sk-line {
  height: 14px;
  margin-bottom: var(--space-3);
}

.sk-block {
  height: 96px;
  margin-bottom: var(--space-4);
  border-radius: 12px;
}

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
}


@media (max-width: 768px) {
  .page-head h1 {
    font-size: 28px;
  }

  .section-card {
    padding: var(--space-4);
  }

  .address-grid {
    grid-template-columns: 1fr;
  }

  .steps {
    padding: var(--space-3);
  }

  .step-label {
    display: none;
  }

  .step {
    flex: 1;
  }

  .step-line {
    display: block;
  }

  .checkout-item {
    flex-wrap: wrap;
  }

  .item-price {
    margin-left: auto;
  }

  .submit-bar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    margin: 0;
    border-radius: 0;
    padding: 10px var(--space-4) calc(10px + env(safe-area-inset-bottom));
    border-top: 1px solid var(--color-separator);
    box-shadow: none;
  }

  .submit-left {
    display: none;
  }

  .submit-right {
    margin-left: auto;
  }

  .checkout-page {
    padding-bottom: 88px;
  }

  .result-actions {
    flex-direction: column;
  }

  .result-actions .submit-btn,
  .result-actions .ghost-btn {
    width: 100%;
    margin: 0;
  }
}
</style>
