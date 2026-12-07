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
    <el-breadcrumb separator="/" class="breadcrumb">
      <el-breadcrumb-item :to="{ path: '/orders' }">我的订单</el-breadcrumb-item>
      <el-breadcrumb-item>订单详情</el-breadcrumb-item>
    </el-breadcrumb>

    <div v-if="loading" class="panel loading-panel">
      <div class="sk sk-hero" />
      <div class="sk sk-line w40" />
      <div class="sk sk-block" />
      <div class="sk sk-line w60" />
    </div>

    <template v-else-if="detail">
      <div class="status-hero panel" :class="statusTheme">
        <div class="hero-copy">
          <h1>{{ detail.statusText }}</h1>
          <p>{{ statusDesc }}</p>
          <span class="hero-order-no">订单号：{{ detail.orderNo }}</span>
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
          <button type="button" class="hero-btn ghost" @click="router.push('/orders')">
            返回订单列表
          </button>
        </div>
      </div>

      <div v-if="showLogistics" class="panel section-card">
        <div class="section-head">
          物流信息
          <span v-if="shipment?.statusText" class="head-tag">{{ shipment.statusText }}</span>
          <router-link :to="`/orders/${detail.id}/logistics`" class="head-link">
            查看完整轨迹 →
          </router-link>
        </div>

        <div v-if="shipment?.trackingNo" class="logistics-meta">
          <span>{{ shipment.carrier || '快递' }}</span>
          <span class="tracking-no">运单号：{{ shipment.trackingNo }}</span>
          <span v-if="shipment.shippedAt" class="ship-time">
            发货时间：{{ formatDate(shipment.shippedAt) }}
          </span>
        </div>

        <el-timeline v-if="timelineSteps.length" class="timeline">
          <el-timeline-item
            v-for="(step, index) in timelineSteps"
            :key="`${step.time}-${index}`"
            :timestamp="formatDate(step.time)"
            placement="top"
            :type="index === 0 ? 'primary' : ''"
          >
            <span :class="{ 'latest-step': index === 0 }">{{ step.desc }}</span>
          </el-timeline-item>
        </el-timeline>

        <div v-else class="logistics-empty">商家正在备货，暂无物流轨迹</div>
      </div>

      <div class="panel section-card">
        <div class="section-head">收货信息</div>
        <div v-if="detail.receiver" class="receiver">
          <span class="receiver-name">{{ detail.receiver.name }}</span>
          <span class="receiver-phone">{{ detail.receiver.phone }}</span>
          <p class="receiver-address">{{ detail.receiver.address }}</p>
        </div>
        <div v-else class="muted">暂无收货信息</div>
      </div>

      <div class="panel section-card">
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
          <span class="item-price">¥{{ item.price }}</span>
          <span class="item-qty">× {{ item.quantity }}</span>
          <span class="item-amount">¥{{ item.amount }}</span>
        </div>
      </div>

      <div class="panel section-card">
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
      </div>

      <div v-if="refunds.length" class="panel section-card">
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
              退款原因：{{ refundReasonText(refund.reasonType)
              }}<template v-if="refund.reasonDesc"> · {{ refund.reasonDesc }}</template>
            </div>
            <div v-if="refund.rejectReason" class="refund-reject">
              商家拒绝原因：{{ refund.rejectReason }}
            </div>
            <div class="refund-time">申请时间：{{ formatDate(refund.appliedAt) }}</div>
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
      </div>

      <div class="panel section-card">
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
      </div>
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
            退款金额 <span>¥{{ detail.payableAmount }}</span>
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

.breadcrumb {
  margin-bottom: 16px;
  font-size: 13px;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.status-hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 26px 30px;
  margin-bottom: 16px;
  color: #fff;
  border: none;
  overflow: hidden;
}

.theme-pending {
  background: linear-gradient(120deg, #ff7a45, #e02e24);
}

.theme-shipping {
  background: linear-gradient(120deg, #ffb347, #fa8c16);
}

.theme-transit {
  background: linear-gradient(120deg, #5b9dff, #2f6fed);
}

.theme-done {
  background: linear-gradient(120deg, #4ecb8b, #1f9d63);
}

.theme-closed {
  background: linear-gradient(120deg, #b6bac2, #8c9099);
}

.hero-copy h1 {
  margin: 0;
  font-size: 26px;
  letter-spacing: 1px;
}

.hero-copy p {
  margin: 10px 0 0;
  font-size: 13px;
  opacity: 0.9;
}

.hero-order-no {
  display: inline-block;
  margin-top: 12px;
  font-size: 12px;
  opacity: 0.8;
}

.hero-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.hero-btn {
  height: 36px;
  padding: 0 20px;
  border-radius: 999px;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.hero-btn.ghost {
  border: 1px solid rgba(255, 255, 255, 0.6);
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
}

.hero-btn.ghost:hover {
  background: rgba(255, 255, 255, 0.22);
}

.hero-btn.solid {
  border: none;
  background: #fff;
  color: #e02e24;
  font-weight: 600;
}

.hero-btn.solid:hover {
  transform: translateY(-1px);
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

.head-tag {
  padding: 2px 9px;
  border-radius: 999px;
  background: #eef4ff;
  color: #2f6fed;
  font-size: 12px;
  font-weight: 500;
}

.head-link {
  margin-left: auto;
  font-size: 12px;
  font-weight: 400;
  color: #2f6fed;
}

.head-link:hover {
  text-decoration: underline;
}

.logistics-meta {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  padding: 12px 16px;
  margin-bottom: 12px;
  border-radius: 10px;
  background: #fafbfc;
  font-size: 13px;
  color: #555;
}

.tracking-no {
  color: #333;
  font-weight: 500;
}

.ship-time {
  color: #a8abb2;
  font-size: 12px;
}

.timeline {
  padding: 4px 4px 0;
}

.latest-step {
  color: #e02e24;
  font-weight: 500;
}

.logistics-empty {
  padding: 18px 16px;
  border-radius: 10px;
  background: #fafbfc;
  color: #909399;
  font-size: 13px;
}

.receiver-name {
  font-size: 15px;
  font-weight: 600;
  color: #333;
}

.receiver-phone {
  margin-left: 12px;
  font-size: 13px;
  color: #777;
}

.receiver-address {
  margin: 8px 0 0;
  font-size: 14px;
  line-height: 1.6;
  color: #666;
}

.detail-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 0;
}

.detail-item + .detail-item {
  border-top: 1px solid #f8f8f8;
}

.item-thumb {
  width: 68px;
  height: 68px;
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
  width: 90px;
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

.refund-item {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 0;
}

.refund-item + .refund-item {
  border-top: 1px solid #f8f8f8;
}

.refund-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.refund-top {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.refund-no {
  font-size: 13px;
  color: #555;
  font-weight: 500;
}

.refund-tag {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
}

.refund-0 {
  background: #fff7e6;
  color: #d48806;
}

.refund-1 {
  background: #eef4ff;
  color: #2f6fed;
}

.refund-2 {
  background: #edf9f1;
  color: #1f9d63;
}

.refund-3 {
  background: #fff1f0;
  color: #e02e24;
}

.refund-4 {
  background: #f5f7fa;
  color: #909399;
}

.refund-reason {
  font-size: 13px;
  color: #666;
  word-break: break-all;
}

.refund-reject {
  font-size: 13px;
  color: #e02e24;
  word-break: break-all;
}

.refund-time {
  font-size: 12px;
  color: #a8abb2;
}

.refund-side {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.refund-amount {
  font-size: 16px;
  font-weight: 600;
  color: #e02e24;
}

.refund-revoke {
  height: 28px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid #ffd0c9;
  background: #fff;
  color: #e02e24;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
}

.refund-revoke:hover {
  background: #fff1f0;
}

.refund-goods {
  margin-bottom: 16px;
  padding: 12px 14px;
  border: 1px solid #f0f0f0;
  border-radius: 10px;
}

.refund-goods-title {
  margin-bottom: 10px;
  font-size: 13px;
  font-weight: 600;
  color: #333;
}

.refund-goods-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 0;
  border-bottom: 1px dashed #f2f2f2;
}

.refund-goods-row:last-child {
  border-bottom: none;
}

.refund-goods-specs {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: #909399;
}

.refund-dialog-amount {
  padding: 10px 14px;
  margin-bottom: 16px;
  border-radius: 10px;
  background: #fff7f5;
  font-size: 13px;
  color: #666;
}

.refund-dialog-amount span {
  margin-left: 6px;
  font-size: 20px;
  font-weight: 700;
  color: #e02e24;
}

.refund-dialog-tip {
  margin: 0;
  font-size: 12px;
  color: #a8abb2;
}

.info-row {
  display: flex;
  align-items: baseline;
  gap: 16px;
  padding: 7px 0;
  font-size: 13px;
}

.info-label {
  width: 76px;
  flex-shrink: 0;
  color: #999;
}

.info-value {
  color: #555;
  word-break: break-all;
}

.muted {
  color: #909399;
  font-size: 13px;
}

.empty-panel {
  padding: 48px 0;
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

.sk-hero {
  height: 120px;
  border-radius: 14px;
  margin-bottom: 20px;
}

.sk-line {
  height: 14px;
  border-radius: 7px;
  margin-bottom: 16px;
}

.sk-block {
  height: 110px;
  border-radius: 12px;
  margin-bottom: 16px;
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
  .status-hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px;
  }

  .hero-actions {
    justify-content: flex-start;
  }

  .detail-item {
    flex-wrap: wrap;
    gap: 10px;
  }

  .item-info {
    flex-basis: calc(100% - 84px);
  }

  .item-price {
    width: auto;
    margin-left: 82px;
  }
}
</style>
