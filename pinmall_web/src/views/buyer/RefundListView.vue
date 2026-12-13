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
    <div class="page-head">
      <div class="head-left">
        <h1>退款/售后</h1>
        <span v-if="total" class="head-count">共 {{ total }} 笔</span>
      </div>
      <router-link to="/orders" class="back-link">← 返回我的订单</router-link>
    </div>

    <div class="status-tabs">
      <button
        v-for="tab in statusTabs"
        :key="tab.label"
        type="button"
        class="status-tab"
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
      <div v-for="refund in refunds" :key="refund.refundId" class="panel refund-card">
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
              <span>{{ item.title }}</span>
              <span>× {{ item.quantity }}</span>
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
      </div>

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
        退款单：{{ returnTarget?.refundNo }}，请填写寄回商品的快递信息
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
        <el-timeline v-if="trackList.length">
          <el-timeline-item
            v-for="track in trackList"
            :key="track.id"
            :timestamp="formatDate(track.happenedAt)"
            placement="top"
          >
            {{ track.description }}
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else-if="!trackLoading" description="暂无退货物流轨迹" :image-size="60" />
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.refund-list-page {
  width: 100%;
}

.track-wrap {
  min-height: 80px;
}

.page-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.head-left {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.page-head h1 {
  margin: 0;
  font-size: 22px;
  color: #222;
}

.head-count {
  font-size: 13px;
  color: #999;
}

.back-link {
  font-size: 13px;
  color: #e02e24;
}

.back-link:hover {
  text-decoration: underline;
}

.status-tabs {
  display: flex;
  gap: 4px;
  overflow-x: auto;
  padding: 8px 12px;
  margin-bottom: 16px;
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.status-tab {
  flex-shrink: 0;
  padding: 8px 18px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: #666;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s;
}

.status-tab:hover {
  color: #e02e24;
  background: #fff5f3;
}

.status-tab.active {
  color: #e02e24;
  background: #fff1f0;
  font-weight: 600;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.refund-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.refund-card {
  overflow: hidden;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 20px;
  background: #fffbfa;
  border-bottom: 1px dashed #f0f0f0;
}

.head-meta {
  display: flex;
  align-items: baseline;
  gap: 14px;
  flex-wrap: wrap;
  min-width: 0;
}

.refund-no {
  font-size: 13px;
  color: #555;
  font-weight: 500;
}

.refund-date {
  font-size: 12px;
  color: #a8abb2;
}

.refund-tag {
  flex-shrink: 0;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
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

.card-body {
  padding: 12px 20px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.body-row {
  display: flex;
  align-items: baseline;
  gap: 12px;
  font-size: 13px;
}

.row-label {
  width: 64px;
  flex-shrink: 0;
  color: #999;
}

.row-value {
  color: #555;
  word-break: break-all;
}

.row-value.reject {
  color: #e02e24;
}

.order-link {
  color: #2f6fed;
}

.order-link:hover {
  text-decoration: underline;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 13px 20px;
  border-top: 1px dashed #f0f0f0;
  flex-wrap: wrap;
}

.foot-amount {
  font-size: 14px;
  color: #333;
  font-weight: 600;
}

.foot-amount i {
  font-style: normal;
  font-size: 12px;
  color: #e02e24;
  margin-right: 2px;
}

.foot-amount {
  color: #e02e24;
}

.foot-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.btn {
  height: 32px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid transparent;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.btn-ghost {
  border-color: #e8e8e8;
  background: #fff;
  color: #666;
}

.btn-ghost:hover {
  border-color: #ffb3ab;
  color: #e02e24;
}

.btn-plain {
  border-color: #ffd0c9;
  background: #fff;
  color: #e02e24;
}

.btn-plain:hover {
  background: #fff1f0;
}

.pager {
  margin-top: 20px;
  display: flex;
  justify-content: center;
}

.empty-panel {
  padding: 48px 0;
}

.loading-wrap {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.skeleton-card {
  padding: 20px;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 14px;
  border-radius: 7px;
  margin-bottom: 16px;
}

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
}

.w30 {
  width: 30%;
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
  .card-head,
  .card-foot {
    padding: 12px 14px;
  }

  .card-body {
    padding: 10px 14px;
  }

  .card-foot {
    align-items: flex-start;
    flex-direction: column;
  }

  .foot-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
.refund-items {
  margin: 6px 0;
  padding: 8px 12px;
  border-radius: 8px;
  background: #fafbfc;
}

.refund-item-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 4px 0;
  font-size: 13px;
  color: #555;
}

.return-tip {
  margin: 0 0 14px;
  font-size: 13px;
  color: #666;
}
</style>
