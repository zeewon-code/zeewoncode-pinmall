<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getMyRefunds, cancelRefund, submitReturnShipment, getRefundTracks } from '@/api/order'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const refunds = ref([])
const total = ref(0)
const pageSize = 5
const returnVisible = ref(false)
const returnSaving = ref(false)
const returnTarget = ref(null)
const returnForm = reactive({ carrier: '', trackingNo: '' })

const carrierOptions = [
  '顺丰速运',
  '京东物流',
  '中通快递',
  '圆通速递',
  '申通快递',
  '韵达快递',
  '极兔速递',
  '邮政EMS',
  '德邦快递',
  '其他快递'
]

const trackVisible = ref(false)
const trackLoading = ref(false)
const trackList = ref([])
const trackTarget = ref(null)

const reasonLabels = {
  1: '不想要了',
  2: '信息填错',
  3: '商品缺货',
  4: '其他'
}

const statusTabs = [
  { label: '全部', value: null },
  { label: '待商家处理', value: 0 },
  { label: '退款/退货中', value: 1 },
  { label: '退款成功', value: 2 },
  { label: '商家拒绝', value: 3 },
  { label: '已撤销', value: 4 }
]

const status = computed(() => {
  const raw = route.query.status
  return raw === undefined || raw === '' ? null : Number(raw)
})

const page = computed(() => Number(route.query.page) || 1)

function updateQuery(patch) {
  const query = { ...route.query, ...patch }
  Object.keys(query).forEach((key) => {
    if (query[key] === undefined || query[key] === null || query[key] === '') {
      delete query[key]
    }
  })
  router.replace({ query })
}

function changeStatus(value) {
  if (status.value === value) return
  updateQuery({ status: value ?? undefined, page: 1 })
}

function handlePageChange(current) {
  updateQuery({ page: current })
}

async function fetchRefunds() {
  loading.value = true
  try {
    const data = await getMyRefunds({
      status: status.value,
      page: page.value,
      size: pageSize
    })
    refunds.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    refunds.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

watch(() => route.query, fetchRefunds, { immediate: true })

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function reasonText(refund) {
  const label = reasonLabels[refund.reasonType] || '其他'
  return refund.reasonDesc ? `${label} · ${refund.reasonDesc}` : label
}

function canCancelRefund(refund) {
  return (
    refund.status === 0 ||
    (refund.refundType === 2 && refund.status === 1 && refund.returnStatus === 1)
  )
}

async function handleCancel(refund) {
  const isApprovedReturn = refund.status === 1
  try {
    await ElMessageBox.confirm(
      isApprovedReturn
        ? '商家已同意退货，取消后本次退货将关闭，确定取消吗？'
        : '确定撤销这笔退款申请吗？',
      '提示',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    await cancelRefund(refund.refundId)
    ElMessage.success(isApprovedReturn ? '已取消退货' : '已撤销退款申请')
    await fetchRefunds()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

function openReturnDialog(refund) {
  returnTarget.value = refund
  returnForm.carrier = ''
  returnForm.trackingNo = ''
  returnVisible.value = true
}

async function openTracks(refund) {
  trackTarget.value = refund
  trackVisible.value = true
  trackLoading.value = true
  try {
    trackList.value = (await getRefundTracks(refund.refundId)) || []
  } catch (e) {
    trackList.value = []
  } finally {
    trackLoading.value = false
  }
}

async function submitReturn() {
  if (!returnForm.carrier.trim()) {
    ElMessage.warning('请填写退货快递公司')
    return
  }
  if (!/^[A-Za-z0-9-]{6,40}$/.test(returnForm.trackingNo.trim())) {
    ElMessage.warning('退货运单号格式不正确')
    return
  }
  returnSaving.value = true
  try {
    await submitReturnShipment(returnTarget.value.refundId, {
      carrier: returnForm.carrier.trim(),
      trackingNo: returnForm.trackingNo.trim()
    })
    ElMessage.success('退货物流已提交')
    returnVisible.value = false
    await fetchRefunds()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    returnSaving.value = false
  }
}
</script>

<template>
  <div class="refund-list-page">
    <header class="page-head">
      <div class="head-left">
        <h1>退款/售后</h1>
        <p class="page-subtitle">{{ total ? `共 ${total} 笔记录` : '退款申请与进度查询' }}</p>
      </div>
    </header>

    <router-link to="/orders" class="back-link">
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
      我的订单
    </router-link>

    <div class="segmented" role="tablist" aria-label="退款状态">
      <button
        v-for="tab in statusTabs"
        :key="tab.label"
        type="button"
        role="tab"
        class="segment"
        :aria-selected="status === tab.value"
        :class="{ active: status === tab.value }"
        @click="changeStatus(tab.value)"
      >
        {{ tab.label }}
      </button>
    </div>

    <div v-if="loading" class="loading-wrap">
      <div v-for="n in 3" :key="n" class="panel refund-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-line w60" />
        <div class="sk sk-line w30" />
      </div>
    </div>

    <div v-else-if="refunds.length" class="refund-list">
      <article
        v-for="(refund, index) in refunds"
        :key="refund.refundId"
        class="panel refund-card"
        :style="{ animationDelay: `${index * 30}ms` }"
      >
        <div class="card-head">
          <div class="head-meta">
            <span class="refund-no">退款单号 {{ refund.refundNo }}</span>
            <span class="refund-date">{{ formatDate(refund.appliedAt) }}</span>
          </div>
          <span class="refund-tag" :class="`refund-${refund.status}`">
            {{ refund.statusText }}
          </span>
        </div>

        <div class="card-body">
          <div class="body-row">
            <span class="row-label">关联订单</span>
            <router-link :to="`/orders/${refund.orderId}`" class="order-link">
              {{ refund.orderNo }}
            </router-link>
          </div>
          <div v-if="refund.refundType === 2" class="body-row">
            <span class="row-label">售后类型</span>
            <span class="row-value">退货退款</span>
          </div>
          <div v-if="refund.items?.length" class="refund-items">
            <div v-for="item in refund.items" :key="item.id" class="refund-item-row">
              <span class="item-title">{{ item.title }}</span>
              <span class="item-qty">× {{ item.quantity }}</span>
            </div>
          </div>
          <div v-if="refund.returnStatusText" class="body-row">
            <span class="row-label">退货状态</span>
            <span class="row-value">{{ refund.returnStatusText }}</span>
          </div>
          <div v-if="refund.returnTrackingNo" class="body-row">
            <span class="row-label">退货物流</span>
            <span class="row-value">
              {{ refund.returnCarrier }} {{ refund.returnTrackingNo }}
            </span>
          </div>
          <div v-if="refund.returnAddress" class="body-row">
            <span class="row-label">退货地址</span>
            <span class="row-value">
              {{ refund.returnReceiver }} {{ refund.returnPhone }} {{ refund.returnAddress }}
            </span>
          </div>
          <div class="body-row">
            <span class="row-label">退款原因</span>
            <span class="row-value">{{ reasonText(refund) }}</span>
          </div>
          <div v-if="refund.rejectReason" class="body-row">
            <span class="row-label">拒绝原因</span>
            <span class="row-value reject">{{ refund.rejectReason }}</span>
          </div>
          <div v-if="refund.refundedAt" class="body-row">
            <span class="row-label">退款时间</span>
            <span class="row-value">{{ formatDate(refund.refundedAt) }}</span>
          </div>
        </div>

        <div class="card-foot">
          <span class="foot-amount">退款金额 <i>¥</i>{{ refund.amount }}</span>
          <div class="foot-actions">
            <button
              v-if="refund.refundType === 2 && refund.status === 1 && refund.returnStatus === 1"
              type="button"
              class="btn btn-primary"
              @click="openReturnDialog(refund)"
            >
              填写退货物流
            </button>
            <button
              v-if="canCancelRefund(refund)"
              type="button"
              class="btn btn-plain"
              @click="handleCancel(refund)"
            >
              {{ refund.status === 0 ? '撤销申请' : '取消退货' }}
            </button>
            <button
              v-if="refund.returnTrackingNo"
              type="button"
              class="btn btn-ghost"
              @click="openTracks(refund)"
            >
              退货物流
            </button>
            <button
              type="button"
              class="btn btn-ghost"
              @click="router.push(`/orders/${refund.orderId}`)"
            >
              查看订单
            </button>
          </div>
        </div>
      </article>

      <div class="pager">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :page-size="pageSize"
          :current-page="page"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <div v-else class="panel empty-panel">
      <el-empty :description="status === null ? '还没有退款记录' : '该状态下暂无退款记录'">
        <router-link to="/orders">
          <el-button type="danger" round>查看我的订单</el-button>
        </router-link>
      </el-empty>
    </div>

    <el-dialog v-model="returnVisible" title="填写退货物流" width="440px" append-to-body>
      <p class="return-tip">
        退款单 {{ returnTarget?.refundNo }}，请填写寄回商品的快递信息
      </p>
      <el-form label-position="top">
        <el-form-item label="快递公司" required>
          <el-select
            v-model="returnForm.carrier"
            placeholder="请选择快递公司"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="carrier in carrierOptions"
              :key="carrier"
              :label="carrier"
              :value="carrier"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="运单号" required>
          <el-input v-model="returnForm.trackingNo" maxlength="40" placeholder="请输入退货运单号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="returnVisible = false">取消</el-button>
        <el-button type="primary" :loading="returnSaving" @click="submitReturn">
          提交退货物流
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="trackVisible" title="退货物流轨迹" width="480px" append-to-body>
      <p v-if="trackTarget" class="return-tip">
        {{ trackTarget.returnCarrier }} {{ trackTarget.returnTrackingNo }}
      </p>
      <div v-loading="trackLoading" class="track-wrap">
        <div v-if="trackList.length" class="timeline">
          <div v-for="(track, index) in trackList" :key="track.id" class="timeline-item" :class="{ latest: index === 0 }">
            <span class="timeline-dot" />
            <div class="timeline-body">
              <span class="timeline-desc">{{ track.description }}</span>
              <span class="timeline-time">{{ formatDate(track.happenedAt) }}</span>
            </div>
          </div>
        </div>
        <el-empty v-else-if="!trackLoading" description="暂无退货物流轨迹" :image-size="60" />
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.refund-list-page {
  width: 100%;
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

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 36px;
  margin-top: var(--space-2);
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

.segmented {
  display: flex;
  gap: 3px;
  margin-top: var(--space-2);
  padding: 3px;
  border-radius: 10px;
  background: #e3e3e8;
  overflow-x: auto;
  scrollbar-width: none;
}

.segmented::-webkit-scrollbar {
  display: none;
}

.segment {
  height: 32px;
  padding: 0 14px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 14px;
  white-space: nowrap;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) var(--ease-out);
}

.segment.active {
  background: var(--color-surface);
  color: var(--color-label);
  font-weight: 600;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.12);
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.loading-wrap,
.refund-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.refund-card {
  padding: var(--space-4) var(--space-5);
  animation: rise var(--motion-base) var(--ease-out) backwards;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  padding-bottom: var(--space-3);
  border-bottom: 1px solid var(--color-separator);
}

.head-meta {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
  flex-wrap: wrap;
}

.refund-no {
  font-size: 13px;
  color: var(--color-label);
  font-variant-numeric: tabular-nums;
}

.refund-date {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.refund-tag {
  padding: 3px 10px;
  border-radius: var(--radius-pill);
  font-size: 12px;
  font-weight: 600;
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.refund-0 {
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
}

.refund-1 {
  background: rgba(0, 122, 255, 0.12);
  color: #0062cc;
}

.refund-2 {
  background: rgba(52, 199, 89, 0.14);
  color: #1f9d63;
}

.refund-3 {
  background: rgba(255, 59, 48, 0.12);
  color: var(--color-brand);
}

.card-body {
  padding: var(--space-2) 0;
}

.body-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-4);
  padding: 8px 0;
  border-bottom: 1px solid var(--color-separator);
  font-size: 13px;
}

.body-row:last-child {
  border-bottom: none;
}

.row-label {
  flex-shrink: 0;
  color: var(--color-label-secondary);
}

.row-value {
  text-align: right;
  color: var(--color-label);
  line-height: 1.5;
}

.row-value.reject {
  color: var(--color-brand);
}

.order-link {
  color: var(--color-brand);
  font-variant-numeric: tabular-nums;
}

.refund-items {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: var(--space-2) 0;
  border-bottom: 1px solid var(--color-separator);
}

.refund-item-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  font-size: 13px;
}

.item-title {
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-qty {
  flex-shrink: 0;
  color: var(--color-label-secondary);
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-separator);
}

.foot-amount {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.foot-amount i {
  font-style: normal;
  margin: 0 1px;
}

.foot-actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
}

.btn {
  height: 34px;
  padding: 0 14px;
  border: none;
  border-radius: var(--radius-pill);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.btn-primary {
  background: var(--color-brand);
  color: #fff;
  font-weight: 600;
}

.btn-primary:hover {
  opacity: 0.9;
}

.btn-ghost {
  background: var(--color-bg);
  color: var(--color-label);
}

.btn-ghost:hover {
  background: #e9e9ee;
}

.btn-plain {
  background: transparent;
  color: var(--color-label-secondary);
}

.btn-plain:hover {
  color: var(--color-brand);
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: var(--space-2);
}

.pager :deep(.el-pager li),
.pager :deep(.btn-prev),
.pager :deep(.btn-next) {
  border-radius: 8px;
}

.pager :deep(.el-pager li.is-active) {
  background: var(--color-brand);
  color: #fff;
}

.empty-panel {
  margin-top: var(--space-4);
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

:deep(.el-input__wrapper) {
  border-radius: 10px;
  background: var(--color-bg);
  box-shadow: none;
}

.return-tip {
  margin: 0 0 var(--space-3);
  font-size: 13px;
  color: var(--color-label-secondary);
}

.track-wrap {
  min-height: 100px;
}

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
}

.timeline-desc {
  font-size: 14px;
  line-height: 1.5;
  color: var(--color-label);
}

.timeline-time {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.skeleton-card {
  animation: none;
}

.sk {
  background: #ececf1;
  border-radius: 8px;
  animation: pulse 1.4s ease-in-out infinite;
}

.sk-line {
  height: 12px;
  margin-bottom: 10px;
}

.w30 {
  width: 30%;
}

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
}

@keyframes rise {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: none;
  }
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
  .page-head h1 {
    font-size: 28px;
  }

  .refund-card {
    padding: var(--space-3) var(--space-4);
  }

  .body-row {
    flex-direction: column;
    align-items: flex-start;
    gap: 2px;
  }

  .row-value {
    text-align: left;
  }

  .foot-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
