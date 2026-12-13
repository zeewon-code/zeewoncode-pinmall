<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOrderDetail, getShipment, payOrder, cancelOrder, receiveOrder, applyRefund, getOrderRefunds, cancelRefund } from '@/api/order'
import { addCart } from '@/api/cart'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const detail = ref(null)
const shipment = ref(null)
const brokenImages = ref(new Set())
const refunds = ref([])
const refundDialogVisible = ref(false)
const refundSubmitting = ref(false)
const refundForm = ref({ reasonType: null, reasonDesc: '' })
const refundItems = ref([])
const rebuying = ref(false)

const reasonOptions = [
  { label: '不想要了', value: 1 },
  { label: '信息填错', value: 2 },
  { label: '商品缺货', value: 3 },
  { label: '其他', value: 4 }
]

const activeRefund = computed(() =>
  (refunds.value || []).find((item) => item.status === 0 || item.status === 1)
)

const canApplyRefund = computed(
  () =>
    [1, 2, 3, 6].includes(detail.value?.status) &&
    !activeRefund.value
)

const isReturnRefund = computed(
  () => detail.value?.status === 2 || detail.value?.status === 3
)

const status = computed(() => detail.value?.status ?? -1)

const statusDesc = computed(() => {
  switch (status.value) {
    case 0:
      return '请尽快完成支付，超时订单将自动关闭'
    case 1:
      return '商家正在备货，请耐心等待发货'
    case 2:
      return '商品已发出，请留意物流信息'
    case 3:
      return '订单已完成，感谢你的购买'
    case 4:
      return '订单已取消'
    case 5:
      return '订单已关闭'
    case 6:
      return '拼团进行中，成团后商家会尽快发货'
    default:
      return ''
  }
})

const statusTheme = computed(() => {
  switch (status.value) {
    case 0:
      return 'theme-pending'
    case 1:
      return 'theme-shipping'
    case 2:
      return 'theme-transit'
    case 3:
      return 'theme-done'
    case 6:
      return 'theme-pending'
    default:
      return 'theme-closed'
  }
})

const showLogistics = computed(() => {
  if (!shipment.value) return false
  return (
    Boolean(shipment.value.trackingNo) ||
    (shipment.value.steps?.length || 0) > 0 ||
    status.value === 2 ||
    status.value === 3
  )
})

const timelineSteps = computed(() =>
  [...(shipment.value?.steps || [])].sort((a, b) =>
    String(b.time || '').localeCompare(String(a.time || ''))
  )
)

const discountAmount = computed(() => Number(detail.value?.discountAmount || 0))

const itemCount = computed(() =>
  (detail.value?.items || []).reduce((sum, item) => sum + (item.quantity || 0), 0)
)

function markBroken(id) {
  brokenImages.value.add(id)
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

async function fetchShipment() {
  try {
    shipment.value = await getShipment(route.params.id)
  } catch (e) {
    shipment.value = null
  }
}

async function fetchRefunds() {
  try {
    const data = await getOrderRefunds(route.params.id)
    refunds.value = data?.records || []
  } catch (e) {
    refunds.value = []
  }
}

async function fetchDetail() {
  loading.value = true
  detail.value = null
  shipment.value = null
  refunds.value = []
  brokenImages.value = new Set()
  try {
    detail.value = await getOrderDetail(route.params.id)
    await Promise.all([fetchShipment(), fetchRefunds()])
    if (route.query.refund === '1' && canApplyRefund.value) {
      openRefundDialog()
      router.replace({ query: {} })
    }
  } catch (e) {
    detail.value = null
  } finally {
    loading.value = false
  }
}

function refundReasonText(type) {
  return reasonOptions.find((item) => item.value === type)?.label || '其他'
}

function openRefundDialog() {
  refundForm.value = { reasonType: null, reasonDesc: '' }
  refundItems.value = (detail.value?.items || []).map((item) => ({
    orderItemId: item.id,
    title: item.title,
    specs: item.specs,
    max: item.quantity,
    quantity: 1,
    selected: false
  }))
  refundDialogVisible.value = true
}

async function submitRefund() {
  if (!refundForm.value.reasonType) {
    ElMessage.warning(isReturnRefund.value ? '请选择退货原因' : '请选择退款原因')
    return
  }
  const payload = {
    reasonType: refundForm.value.reasonType,
    reasonDesc: refundForm.value.reasonDesc || undefined
  }
  if (isReturnRefund.value) {
    const items = refundItems.value.filter((item) => item.selected)
    if (!items.length) {
      ElMessage.warning('请选择要退货的商品')
      return
    }
    payload.refundType = 2
    payload.items = items.map((item) => ({
      orderItemId: item.orderItemId,
      quantity: item.quantity
    }))
  }
  refundSubmitting.value = true
  try {
    await applyRefund(detail.value.id, payload)
    ElMessage.success(isReturnRefund.value ? '退货申请已提交，等待商家处理' : '退款申请已提交，等待商家处理')
    refundDialogVisible.value = false
    await fetchDetail()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    refundSubmitting.value = false
  }
}

async function handleCancelRefund(refund) {
  try {
    await ElMessageBox.confirm('确定撤销这笔退款申请吗？', '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await cancelRefund(refund.refundId)
    ElMessage.success('已撤销退款申请')
    await fetchDetail()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handleRebuy() {
  const items = (detail.value?.items || []).filter((item) => item.skuId)
  if (!items.length) {
    ElMessage.warning('该订单商品暂不支持再次购买')
    return
  }
  rebuying.value = true
  try {
    for (const item of items) {
      await addCart({ skuId: item.skuId, quantity: item.quantity })
    }
    ElMessage.success('已加入购物车')
    router.push('/cart')
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    rebuying.value = false
  }
}

async function handlePay() {
  try {
    await ElMessageBox.confirm(
      `将使用账户余额支付 ¥${detail.value.payableAmount}，确定支付吗？`,
      '余额支付',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    await payOrder(detail.value.id)
    ElMessage.success('支付成功')
    await fetchDetail()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handleCancel() {
  try {
    await ElMessageBox.confirm('确定取消该订单吗？取消后库存会释放。', '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await cancelOrder(detail.value.id)
    ElMessage.success('订单已取消')
    await fetchDetail()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handleReceive() {
  try {
    await ElMessageBox.confirm('确认已经收到商品了吗？', '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await receiveOrder(detail.value.id)
    ElMessage.success('确认收货成功')
    await fetchDetail()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

watch(() => route.params.id, fetchDetail, { immediate: true })
</script>

<template>
  <div class="order-detail-page">
    <router-link to="/orders" class="back-link">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="m15 6-6 6 6 6" />
      </svg>
      我的订单
    </router-link>

    <div v-if="loading" class="panel loading-panel">
      <div class="sk sk-hero" />
      <div class="sk sk-line w40" />
      <div class="sk sk-block" />
      <div class="sk sk-line w60" />
    </div>

    <template v-else-if="detail">
      <section class="panel status-hero" :class="statusTheme">
        <div class="hero-copy">
          <h1>{{ detail.statusText }}</h1>
          <p class="hero-desc">{{ statusDesc }}</p>
          <span class="hero-order-no">订单号 {{ detail.orderNo }}</span>
        </div>
        <div class="hero-actions">
          <template v-if="detail.status === 0">
            <button type="button" class="hero-btn ghost" @click="handleCancel">
              取消订单
            </button>
            <button type="button" class="hero-btn solid" @click="handlePay">
              去支付
            </button>
          </template>
          <template v-else-if="(detail.status === 1 || detail.status === 6) && canApplyRefund">
            <button type="button" class="hero-btn solid" @click="openRefundDialog">
              申请退款
            </button>
          </template>
          <template v-else-if="detail.status === 2">
            <button
              v-if="canApplyRefund"
              type="button"
              class="hero-btn ghost"
              @click="openRefundDialog"
            >
              申请退货
            </button>
            <button type="button" class="hero-btn solid" @click="handleReceive">
              确认收货
            </button>
          </template>
          <template v-else-if="detail.status === 3">
            <button
              v-if="detail.reviewed"
              type="button"
              class="hero-btn ghost"
              disabled
            >
              已评价
            </button>
            <button
              v-else
              type="button"
              class="hero-btn solid"
              @click="router.push('/orders/unreviewed')"
            >
              去评价
            </button>
            <button
              v-if="canApplyRefund"
              type="button"
              class="hero-btn ghost"
              @click="openRefundDialog"
            >
              申请退货
            </button>
          </template>
          <button
            v-if="detail.status >= 3"
            type="button"
            class="hero-btn ghost"
            :disabled="rebuying"
            @click="handleRebuy"
          >
            {{ rebuying ? '加入中…' : '再次购买' }}
          </button>
        </div>
      </section>

      <section v-if="showLogistics" class="panel section-card">
        <div class="section-head">
          物流信息
          <span v-if="shipment?.statusText" class="head-tag">{{ shipment.statusText }}</span>
          <router-link :to="`/orders/${detail.id}/logistics`" class="head-link">
            完整轨迹
          </router-link>
        </div>

        <div v-if="shipment?.trackingNo" class="logistics-meta">
          <span>{{ shipment.carrier || '快递' }}</span>
          <span class="tracking-no">运单号 {{ shipment.trackingNo }}</span>
          <span v-if="shipment.shippedAt" class="ship-time">
            {{ formatDate(shipment.shippedAt) }}
          </span>
        </div>

        <div v-if="timelineSteps.length" class="timeline">
          <div
            v-for="(step, index) in timelineSteps"
            :key="`${step.time}-${index}`"
            class="timeline-item"
            :class="{ latest: index === 0 }"
          >
            <span class="timeline-dot" />
            <div class="timeline-body">
              <span class="timeline-desc" :class="{ 'latest-step': index === 0 }">
                {{ step.desc }}
              </span>
              <span class="timeline-time">{{ formatDate(step.time) }}</span>
            </div>
          </div>
        </div>

        <div v-else class="logistics-empty">商家正在备货，暂无物流轨迹</div>
      </section>

      <section class="panel section-card">
        <div class="section-head">收货信息</div>
        <div v-if="detail.receiver" class="receiver">
          <span class="receiver-name">{{ detail.receiver.name }}</span>
          <span class="receiver-phone">{{ detail.receiver.phone }}</span>
          <p class="receiver-address">{{ detail.receiver.address }}</p>
        </div>
        <div v-else class="muted">暂无收货信息</div>
      </section>

      <section class="panel section-card">
        <div class="section-head">商品清单</div>
        <div v-for="item in detail.items || []" :key="item.id" class="detail-item">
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
            <span class="item-specs">{{ item.specs || '默认规格' }}</span>
          </div>
          <div class="item-right">
            <span class="item-price">¥{{ item.price }} × {{ item.quantity }}</span>
            <span class="item-amount">¥{{ item.amount }}</span>
          </div>
        </div>
      </section>

      <section class="panel section-card">
        <div class="section-head">金额明细</div>
        <div class="amount-row">
          <span>商品金额</span>
          <span>¥{{ detail.totalAmount }}</span>
        </div>
        <div v-if="discountAmount > 0" class="amount-row">
          <span>优惠金额</span>
          <span class="discount">- ¥{{ detail.discountAmount }}</span>
        </div>
        <div class="amount-row">
          <span>运费</span>
          <span>{{ Number(detail.shippingFee || 0) > 0 ? `+ ¥${detail.shippingFee}` : '包邮' }}</span>
        </div>
        <div class="amount-row total">
          <span>实付金额</span>
          <span class="payable"><i>¥</i>{{ detail.payableAmount }}</span>
        </div>
      </section>

      <section v-if="refunds.length" class="panel section-card">
        <div class="section-head">退款记录</div>
        <div v-for="refund in refunds" :key="refund.refundId" class="refund-item">
          <div class="refund-main">
            <div class="refund-top">
              <span class="refund-no">退款单号 {{ refund.refundNo }}</span>
              <span class="refund-tag" :class="`refund-${refund.status}`">
                {{ refund.statusText }}
              </span>
            </div>
            <div class="refund-reason">
              退款原因 {{ refundReasonText(refund.reasonType)
              }}<template v-if="refund.reasonDesc"> · {{ refund.reasonDesc }}</template>
            </div>
            <div v-if="refund.rejectReason" class="refund-reject">
              商家拒绝原因 {{ refund.rejectReason }}
            </div>
            <div class="refund-time">申请时间 {{ formatDate(refund.appliedAt) }}</div>
          </div>
          <div class="refund-side">
            <span class="refund-amount">¥{{ refund.amount }}</span>
            <button
              v-if="refund.status === 0"
              type="button"
              class="refund-revoke"
              @click="handleCancelRefund(refund)"
            >
              撤销申请
            </button>
          </div>
        </div>
      </section>

      <section class="panel section-card">
        <div class="section-head">订单信息</div>
        <div class="info-row">
          <span class="info-label">订单编号</span>
          <span class="info-value">{{ detail.orderNo }}</span>
        </div>
        <div class="info-row">
          <span class="info-label">下单时间</span>
          <span class="info-value">{{ formatDate(detail.createAt) || '-' }}</span>
        </div>
        <div class="info-row">
          <span class="info-label">订单状态</span>
          <span class="info-value">{{ detail.statusText }}</span>
        </div>
        <div class="info-row">
          <span class="info-label">商品数量</span>
          <span class="info-value">{{ itemCount }} 件</span>
        </div>
      </section>
    </template>

    <div v-else class="panel empty-panel">
      <el-empty description="订单不存在或无权查看">
        <router-link to="/orders">
          <el-button type="danger" round>返回订单列表</el-button>
        </router-link>
      </el-empty>
    </div>

    <el-dialog
      v-model="refundDialogVisible"
      :title="isReturnRefund ? '申请退货' : '申请退款'"
      width="520px"
    >
      <div v-if="detail" class="refund-dialog">
        <div class="refund-dialog-amount">
          <template v-if="isReturnRefund">
            退款金额 <span>按所选商品计算，以商家审核为准</span>
          </template>
          <template v-else>
            退款金额 <span class="amount">¥{{ detail.payableAmount }}</span>
          </template>
        </div>

        <div v-if="isReturnRefund" class="refund-goods">
          <div class="refund-goods-title">选择退货商品</div>
          <div
            v-for="item in refundItems"
            :key="item.orderItemId"
            class="refund-goods-row"
          >
            <el-checkbox v-model="item.selected">{{ item.title }}</el-checkbox>
            <span class="refund-goods-specs">{{ item.specs || '默认规格' }}</span>
            <el-input-number
              v-model="item.quantity"
              :min="1"
              :max="item.max"
              size="small"
              :disabled="!item.selected"
            />
          </div>
        </div>

        <el-form label-position="top">
          <el-form-item :label="isReturnRefund ? '退货原因' : '退款原因'" required>
            <el-select
              v-model="refundForm.reasonType"
              placeholder="请选择退款原因"
              style="width: 100%"
            >
              <el-option
                v-for="opt in reasonOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="补充说明">
            <el-input
              v-model="refundForm.reasonDesc"
              type="textarea"
              :rows="3"
              maxlength="255"
              show-word-limit
              placeholder="选填，最多 255 字"
            />
          </el-form-item>
        </el-form>
        <p class="refund-dialog-tip">
          {{ isReturnRefund ? '商家同意后需填写退货物流，商家确认收货后退款到账' : '提交后需等待商家处理，处理期间可撤销申请' }}
        </p>
      </div>
      <template #footer>
        <el-button @click="refundDialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="refundSubmitting" @click="submitRefund">
          提交申请
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.order-detail-page {
  width: 100%;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 36px;
  margin-bottom: var(--space-3);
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

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

/* 状态头 */
.status-hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-5);
  flex-wrap: wrap;
  padding: var(--space-5);
}

.hero-copy h1 {
  margin: 0;
  font-size: 26px;
  line-height: 1.2;
  font-weight: 700;
  letter-spacing: -0.4px;
  color: var(--color-label);
}

.hero-desc {
  margin: var(--space-2) 0 0;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.hero-order-no {
  display: inline-block;
  margin-top: var(--space-2);
  font-size: 12px;
  color: var(--color-label-tertiary);
  font-variant-numeric: tabular-nums;
}

.hero-actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
}

.hero-btn {
  height: 38px;
  padding: 0 18px;
  border: none;
  border-radius: var(--radius-pill);
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.hero-btn.ghost {
  background: var(--color-bg);
  color: var(--color-label);
}

.hero-btn.ghost:hover:not(:disabled) {
  background: #e9e9ee;
}

.hero-btn.ghost:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.hero-btn.solid {
  background: var(--color-brand);
  color: #fff;
  font-weight: 600;
}

.hero-btn.solid:hover {
  opacity: 0.9;
}

.theme-pending {
  background: linear-gradient(180deg, rgba(255, 149, 0, 0.1), var(--color-surface) 70%);
}

.theme-shipping,
.theme-transit {
  background: linear-gradient(180deg, rgba(0, 122, 255, 0.09), var(--color-surface) 70%);
}

.theme-done {
  background: linear-gradient(180deg, rgba(52, 199, 89, 0.1), var(--color-surface) 70%);
}

.theme-closed {
  background: var(--color-surface);
}

.section-card {
  margin-top: var(--space-4);
  padding: var(--space-5);
}

.section-head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.2px;
  color: var(--color-label);
}

.head-tag {
  padding: 2px 8px;
  border-radius: 6px;
  background: rgba(0, 122, 255, 0.12);
  color: #0062cc;
  font-size: 12px;
  font-weight: 500;
}

.head-link {
  margin-left: auto;
  font-size: 14px;
  font-weight: 400;
  color: var(--color-brand);
}

.logistics-meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-3);
  padding-bottom: var(--space-4);
  margin-bottom: var(--space-4);
  border-bottom: 1px solid var(--color-separator);
  font-size: 13px;
  color: var(--color-label-secondary);
}

.tracking-no {
  color: var(--color-label);
  font-variant-numeric: tabular-nums;
}

/* iOS 时间线 */
.timeline {
  position: relative;
  padding-left: 18px;
}

.timeline-item {
  position: relative;
  display: flex;
  gap: var(--space-3);
  padding-bottom: var(--space-4);
}

.timeline-item:last-child {
  padding-bottom: 0;
}

.timeline-item::before {
  content: '';
  position: absolute;
  left: 4px;
  top: 12px;
  bottom: -4px;
  width: 1px;
  background: var(--color-separator);
}

.timeline-item:last-child::before {
  display: none;
}

.timeline-dot {
  position: absolute;
  left: 0;
  top: 5px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--color-label-tertiary);
}

.timeline-item.latest .timeline-dot {
  background: var(--color-brand);
  box-shadow: 0 0 0 4px var(--color-brand-tint);
}

.timeline-body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.timeline-desc {
  font-size: 14px;
  line-height: 1.5;
  color: var(--color-label-secondary);
}

.timeline-desc.latest-step {
  color: var(--color-label);
  font-weight: 600;
}

.timeline-time {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.logistics-empty {
  padding: var(--space-4) 0;
  text-align: center;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.receiver {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: var(--space-2);
}

.receiver-name {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-label);
}

.receiver-phone {
  font-size: 14px;
  color: var(--color-label-secondary);
  font-variant-numeric: tabular-nums;
}

.receiver-address {
  flex-basis: 100%;
  margin: var(--space-1) 0 0;
  font-size: 14px;
  line-height: 1.55;
  color: var(--color-label-secondary);
}

.muted {
  font-size: 14px;
  color: var(--color-label-secondary);
}

.detail-item {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) 0;
  border-bottom: 1px solid var(--color-separator);
}

.detail-item:last-child {
  border-bottom: none;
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

.item-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
  flex-shrink: 0;
}

.item-price {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.item-amount {
  font-size: 14px;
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

.refund-item {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4) 0;
  border-top: 1px solid var(--color-separator);
}

.refund-item:first-of-type {
  padding-top: 0;
  border-top: none;
}

.refund-main {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.refund-top {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.refund-no {
  font-size: 13px;
  color: var(--color-label);
  font-variant-numeric: tabular-nums;
}

.refund-tag {
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 12px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.refund-0,
.refund-1 {
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
}

.refund-2 {
  background: rgba(52, 199, 89, 0.14);
  color: #1f9d63;
}

.refund-3 {
  background: rgba(255, 59, 48, 0.12);
  color: var(--color-brand);
}

.refund-reason,
.refund-time {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.refund-reject {
  font-size: 13px;
  color: var(--color-brand);
}

.refund-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: var(--space-2);
  flex-shrink: 0;
}

.refund-amount {
  font-size: 16px;
  font-weight: 700;
  color: var(--color-brand);
}

.refund-revoke {
  height: 32px;
  padding: 0 14px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-bg);
  color: var(--color-label);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
}

.refund-revoke:hover {
  background: #e9e9ee;
}

.info-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: 12px 0;
  border-bottom: 1px solid var(--color-separator);
  font-size: 14px;
}

.info-row:last-child {
  border-bottom: none;
}

.info-label {
  color: var(--color-label-secondary);
}

.info-value {
  color: var(--color-label);
  font-variant-numeric: tabular-nums;
}

.empty-panel {
  padding: 48px 0;
}

/* 弹层 */
:deep(.el-dialog) {
  border-radius: 20px;
}

:deep(.el-dialog__title) {
  font-size: 17px;
  font-weight: 600;
}

:deep(.el-input__wrapper),
:deep(.el-textarea__inner) {
  border-radius: 10px;
  background: var(--color-bg);
  box-shadow: none;
}

.refund-dialog {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.refund-dialog-amount {
  font-size: 14px;
  color: var(--color-label-secondary);
}

.refund-dialog-amount span {
  margin-left: var(--space-2);
  font-size: 13px;
}

.refund-dialog-amount .amount {
  font-size: 20px;
  font-weight: 700;
  color: var(--color-brand);
}

.refund-goods {
  padding: var(--space-3) var(--space-4);
  border-radius: 14px;
  background: var(--color-bg);
}

.refund-goods-title {
  margin-bottom: var(--space-2);
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
}

.refund-goods-row {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) 0;
}

.refund-goods-specs {
  flex: 1;
  font-size: 12px;
  color: var(--color-label-secondary);
}

.refund-dialog-tip {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--color-label-tertiary);
}

/* 骨架 */
.loading-panel {
  padding: var(--space-5);
}

.sk {
  background: #ececf1;
  border-radius: 10px;
  animation: pulse 1.4s ease-in-out infinite;
}

.sk-hero {
  height: 120px;
  margin-bottom: var(--space-4);
  border-radius: var(--radius-card);
}

.sk-line {
  height: 14px;
  margin-bottom: var(--space-3);
}

.sk-block {
  height: 88px;
  margin-bottom: var(--space-4);
  border-radius: 12px;
}

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
}

@keyframes pulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.55;
  }
}

@media (max-width: 768px) {
  .status-hero {
    align-items: flex-start;
    padding: var(--space-4);
  }

  .hero-copy h1 {
    font-size: 22px;
  }

  .hero-actions {
    width: 100%;
  }

  .hero-btn {
    flex: 1;
  }

  .section-card {
    padding: var(--space-4);
  }

  .detail-item {
    flex-wrap: wrap;
  }

  .item-right {
    margin-left: auto;
  }
}
</style>
