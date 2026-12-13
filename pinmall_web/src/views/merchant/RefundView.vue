<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMerchantRefunds,
  approveRefund,
  rejectRefund,
  confirmReturnReceipt,
  getRefundTracks
} from '@/api/merchant/refund'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref(null)

const rejectVisible = ref(false)
const rejecting = ref(false)
const rejectTarget = ref(null)
const rejectReason = ref('')

const trackVisible = ref(false)
const trackLoading = ref(false)
const trackList = ref([])
const trackTarget = ref(null)

const approveVisible = ref(false)
const approveSaving = ref(false)
const approveTarget = ref(null)
const returnForm = reactive({
  returnReceiver: '',
  returnPhone: '',
  returnAddress: ''
})

const statusTabs = [
  { label: '全部', value: null },
  { label: '待处理', value: 0 },
  { label: '退款/退货中', value: 1 },
  { label: '退款成功', value: 2 },
  { label: '商家拒绝', value: 3 },
  { label: '用户撤销', value: 4 }
]

const reasonTypeMap = {
  1: '不想要了',
  2: '信息填错',
  3: '商品缺货',
  4: '其他'
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getMerchantRefunds({
      page: page.value,
      size: size.value,
      status: status.value ?? undefined
    })
    list.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function changeStatus(value) {
  if (status.value === value) return
  status.value = value
  page.value = 1
  fetchList()
}

function handlePageChange(current) {
  page.value = current
  fetchList()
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

async function handleApprove(refund) {
  if (refund.refundType === 2) {
    approveTarget.value = refund
    returnForm.returnReceiver = ''
    returnForm.returnPhone = ''
    returnForm.returnAddress = ''
    approveVisible.value = true
    return
  }
  try {
    await ElMessageBox.confirm(
      `确定同意退款 ¥${refund.amount} 吗？退款后订单将关闭并恢复库存。`,
      '同意退款',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    await approveRefund(refund.refundId)
    ElMessage.success('已同意退款')
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function submitApproveReturn() {
  if (!returnForm.returnReceiver.trim()
      || !returnForm.returnPhone.trim()
      || !returnForm.returnAddress.trim()) {
    ElMessage.warning('请填写完整的退货收货信息')
    return
  }
  approveSaving.value = true
  try {
    await approveRefund(approveTarget.value.refundId, {
      returnReceiver: returnForm.returnReceiver.trim(),
      returnPhone: returnForm.returnPhone.trim(),
      returnAddress: returnForm.returnAddress.trim()
    })
    ElMessage.success('已同意退货，等待买家寄回')
    approveVisible.value = false
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    approveSaving.value = false
  }
}

async function handleConfirmReceipt(refund) {
  try {
    await ElMessageBox.confirm(
      `确认已收到退货并退款 ¥${refund.amount} 吗？`,
      '确认收到退货',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    await confirmReturnReceipt(refund.refundId)
    ElMessage.success('已确认收货并退款')
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

function openReject(refund) {
  rejectTarget.value = refund
  rejectReason.value = ''
  rejectVisible.value = true
}

async function submitReject() {
  if (!rejectReason.value.trim()) {
    ElMessage.warning('请填写拒绝原因')
    return
  }
  rejecting.value = true
  try {
    await rejectRefund(rejectTarget.value.refundId, {
      rejectReason: rejectReason.value.trim()
    })
    ElMessage.success('已拒绝退款')
    rejectVisible.value = false
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    rejecting.value = false
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="merchant-refunds">
    <div class="page-head">
      <div class="head-left">
        <h1>退款管理</h1>
        <span v-if="total" class="head-count">共 {{ total }} 笔退款</span>
      </div>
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

    <div v-if="loading" class="refund-list">
      <div v-for="n in 3" :key="n" class="panel refund-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-line w60" />
        <div class="sk sk-line w30" />
      </div>
    </div>

    <div v-else-if="list.length" class="refund-list">
      <div v-for="refund in list" :key="refund.refundId" class="panel refund-card">
        <div class="refund-head">
          <div class="refund-meta">
            <span class="refund-no">退款单 {{ refund.refundNo }}</span>
            <span class="refund-date">{{ formatDate(refund.appliedAt) }}</span>
          </div>
          <span class="status-tag" :class="`status-${refund.status}`">
            {{ refund.statusText }}
          </span>
        </div>

        <div class="refund-body">
          <div class="info-row">
            <span class="info-label">订单号</span>
            <span class="info-value">{{ refund.orderNo }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">退款金额</span>
            <span class="refund-amount">¥{{ refund.amount }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">售后类型</span>
            <span class="info-value">
              <span class="type-tag" :class="refund.refundType === 2 ? 'type-return' : 'type-refund'">
                {{ refund.refundType === 2 ? '退货退款' : '仅退款' }}
              </span>
            </span>
          </div>
          <div v-if="refund.items?.length" class="info-row items-row">
            <span class="info-label">退款商品</span>
            <div class="item-list">
              <div v-for="item in refund.items" :key="item.id" class="item-row">
                <span class="item-title">{{ item.title }}</span>
                <span v-if="item.specs" class="item-specs">{{ item.specs }}</span>
                <span class="item-qty">× {{ item.quantity }}</span>
                <span class="item-amount">¥{{ item.amount }}</span>
              </div>
            </div>
          </div>
          <div class="info-row">
            <span class="info-label">退款原因</span>
            <span class="info-value">
              {{ reasonTypeMap[refund.reasonType] || '其他' }}
              <template v-if="refund.reasonDesc">：{{ refund.reasonDesc }}</template>
            </span>
          </div>
          <div v-if="refund.returnStatusText" class="info-row">
            <span class="info-label">退货状态</span>
            <span class="info-value">{{ refund.returnStatusText }}</span>
          </div>
          <div v-if="refund.returnTrackingNo" class="info-row">
            <span class="info-label">退货物流</span>
            <span class="info-value">
              {{ refund.returnCarrier }} {{ refund.returnTrackingNo }}
              <template v-if="refund.returnShippedAt">
                （{{ formatDate(refund.returnShippedAt) }}）
              </template>
              <el-button link type="primary" class="track-link" @click="openTracks(refund)">
                查看轨迹
              </el-button>
            </span>
          </div>
          <div v-if="refund.returnAddress" class="info-row">
            <span class="info-label">退货地址</span>
            <span class="info-value">
              {{ refund.returnReceiver }} {{ refund.returnPhone }} {{ refund.returnAddress }}
            </span>
          </div>
          <div v-if="refund.receivedAt" class="info-row">
            <span class="info-label">收货时间</span>
            <span class="info-value">{{ formatDate(refund.receivedAt) }}</span>
          </div>
          <div v-if="refund.rejectReason" class="info-row">
            <span class="info-label">拒绝原因</span>
            <span class="info-value reject-text">{{ refund.rejectReason }}</span>
          </div>
        </div>

        <div v-if="refund.status === 0" class="refund-foot">
          <button type="button" class="btn btn-ghost" @click="openReject(refund)">
            拒绝退款
          </button>
          <button type="button" class="btn btn-primary" @click="handleApprove(refund)">
            {{ refund.refundType === 2 ? '同意退货' : '同意退款' }}
          </button>
        </div>
        <div
          v-else-if="refund.refundType === 2 && refund.status === 1 && refund.returnStatus === 2"
          class="refund-foot"
        >
          <button type="button" class="btn btn-primary" @click="handleConfirmReceipt(refund)">
            确认收货并退款
          </button>
        </div>
      </div>

      <div class="pager">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :page-size="size"
          :current-page="page"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <div v-else class="panel empty-panel">
      <el-empty :description="status === null ? '暂无退款申请' : '该状态下暂无退款申请'" />
    </div>

    <el-dialog v-model="rejectVisible" title="拒绝退款" width="440px" append-to-body>
      <p class="reject-tip">
        退款单：{{ rejectTarget?.refundNo }}，金额 ¥{{ rejectTarget?.amount }}
      </p>
      <el-input
        v-model="rejectReason"
        type="textarea"
        :rows="3"
        maxlength="255"
        show-word-limit
        placeholder="请填写拒绝原因，将展示给买家"
      />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="submitReject">
          确认拒绝
        </el-button>
      </template>
    </el-dialog>
    <el-dialog v-model="approveVisible" title="同意退货" width="480px" append-to-body>
      <p class="reject-tip">
        退款单：{{ approveTarget?.refundNo }}，金额 ¥{{ approveTarget?.amount }}，请填写买家寄回的收货地址
      </p>
      <el-form label-position="top">
        <el-form-item label="收货人" required>
          <el-input v-model="returnForm.returnReceiver" maxlength="32" placeholder="请输入收货人姓名" />
        </el-form-item>
        <el-form-item label="联系电话" required>
          <el-input v-model="returnForm.returnPhone" maxlength="20" placeholder="请输入联系电话" />
        </el-form-item>
        <el-form-item label="退货地址" required>
          <el-input
            v-model="returnForm.returnAddress"
            type="textarea"
            :rows="2"
            maxlength="255"
            placeholder="请输入详细退货地址"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="approveVisible = false">取消</el-button>
        <el-button type="primary" :loading="approveSaving" @click="submitApproveReturn">
          确认同意退货
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="trackVisible" title="退货物流轨迹" width="480px" append-to-body>
      <p v-if="trackTarget" class="reject-tip">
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
.merchant-refunds {
  width: 100%;
}

.track-link {
  margin-left: 8px;
}

.track-wrap {
  min-height: 80px;
}

.page-head {
  display: flex;
  align-items: center;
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

.status-tabs {
  display: flex;
  gap: 4px;
  overflow-x: auto;
  padding: 8px 12px;
  margin-bottom: 16px;
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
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
  color: var(--color-brand);
  background: var(--color-brand-tint);
}

.status-tab.active {
  color: var(--color-brand);
  background: var(--color-brand-tint);
  font-weight: 600;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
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

.refund-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 20px;
  background: var(--color-bg);
  border-bottom: 1px dashed var(--color-separator);
}

.refund-meta {
  display: flex;
  align-items: baseline;
  gap: 14px;
  flex-wrap: wrap;
  min-width: 0;
}

.refund-no {
  font-size: 13px;
  font-weight: 500;
  color: #555;
}

.refund-date {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.status-tag {
  flex-shrink: 0;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
}

.status-0 {
  background: var(--color-warning-tint);
  color: var(--color-warning);
}

.status-1 {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.status-2 {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.status-3 {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.status-4 {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.refund-body {
  padding: 14px 20px;
}

.info-row {
  display: flex;
  align-items: baseline;
  gap: 14px;
  padding: 5px 0;
  font-size: 13px;
}

.info-label {
  width: 68px;
  flex-shrink: 0;
  color: #999;
}

.info-value {
  color: #555;
  word-break: break-all;
}

.refund-amount {
  color: var(--color-brand);
  font-size: 16px;
  font-weight: 600;
}

.reject-text {
  color: var(--color-brand);
}

.type-tag {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
}

.type-refund {
  background: var(--color-bg);
  color: #606266;
}

.type-return {
  background: #fff3e8;
  color: #d46b08;
}

.items-row {
  align-items: flex-start;
}

.item-list {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.item-row {
  display: flex;
  align-items: baseline;
  gap: 10px;
  padding: 7px 10px;
  border-radius: 8px;
  background: #fafafa;
  font-size: 13px;
}

.item-title {
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 320px;
}

.item-specs {
  color: #999;
  font-size: 12px;
}

.item-qty {
  color: var(--color-label-secondary);
  font-size: 12px;
}

.item-amount {
  margin-left: auto;
  color: var(--color-brand);
  font-weight: 500;
}

.refund-foot {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding: 12px 20px;
  border-top: 1px dashed var(--color-separator);
}

.btn {
  height: 32px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid transparent;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.btn-ghost {
  border-color: var(--color-separator);
  background: #fff;
  color: #666;
}

.btn-ghost:hover {
  border-color: var(--color-brand-tint);
  color: var(--color-brand);
}

.btn-primary {
  border: none;
  background: var(--color-brand);
  color: #fff;
  font-weight: 500;
  box-shadow: 0 6px 14px rgba(224, 46, 36, 0.22);
}

.btn-primary:hover {
  transform: translateY(-1px);
}

.pager {
  margin-top: 6px;
  display: flex;
  justify-content: center;
}

.empty-panel {
  padding: 48px 0;
}

.reject-tip {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.skeleton-card {
  padding: 20px;
}

.sk {
  background: linear-gradient(90deg, var(--color-bg) 25%, #e9ebef 37%, var(--color-bg) 63%);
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
  .refund-head,
  .refund-body,
  .refund-foot {
    padding-left: 14px;
    padding-right: 14px;
  }
}
</style>
