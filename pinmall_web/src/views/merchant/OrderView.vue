<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMerchantOrders,
  getMerchantOrderDetail,
  shipOrder,
  cancelMerchantOrder,
  getLogisticsCompanies,
  batchShipOrders,
  getMerchantShipment
} from '@/api/merchant/order'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const orders = ref([])
const total = ref(0)
const brokenImages = ref(new Set())
const pageSize = 10

const detailVisible = ref(false)
const detailLoading = ref(false)
const orderDetail = ref(null)

const shipVisible = ref(false)
const shipping = ref(false)
const shipOrderRow = ref(null)
const shipFormRef = ref()
const shipForm = reactive({
  carrier: '',
  trackingNo: ''
})

const companies = ref([])
const selectedIds = ref([])
const batchVisible = ref(false)
const batchSaving = ref(false)
const batchRows = ref([])
const shipment = ref(null)

const shipRules = {
  carrier: [{ required: true, message: '请选择快递公司', trigger: 'change' }],
  trackingNo: [
    { required: true, message: '请输入运单号', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9-]{6,40}$/,
      message: '运单号需为6-40位字母、数字或短横线',
      trigger: 'blur'
    }
  ]
}

const statusTabs = [
  { label: '全部', value: null },
  { label: '待付款', value: 0 },
  { label: '待发货', value: 1 },
  { label: '待成团', value: 6 },
  { label: '待收货', value: 2 },
  { label: '已完成', value: 3 },
  { label: '已取消', value: 4 },
  { label: '已关闭', value: 5 }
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

async function fetchOrders() {
  loading.value = true
  try {
    const data = await getMerchantOrders({
      status: status.value,
      page: page.value,
      size: pageSize
    })
    orders.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    orders.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

watch(() => route.query, () => {
  clearSelection()
  fetchOrders()
}, { immediate: true })

async function loadCompanies() {
  try {
    companies.value = await getLogisticsCompanies()
  } catch (e) {
    companies.value = []
  }
}

onMounted(loadCompanies)

function markBroken(id) {
  brokenImages.value.add(id)
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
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

function itemCount(order) {
  return (order.items || []).reduce((sum, item) => sum + (item.quantity || 0), 0)
}

async function openDetail(order) {
  detailVisible.value = true
  detailLoading.value = true
  orderDetail.value = null
  shipment.value = null
  try {
    orderDetail.value = await getMerchantOrderDetail(order.id)
    getMerchantShipment(order.id)
      .then((data) => {
        shipment.value = data
      })
      .catch(() => {
        shipment.value = null
      })
  } catch (e) {
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

function toggleSelect(order) {
  if (order.status !== 1) return
  const index = selectedIds.value.indexOf(order.id)
  if (index >= 0) {
    selectedIds.value.splice(index, 1)
  } else {
    selectedIds.value.push(order.id)
  }
}

function clearSelection() {
  selectedIds.value = []
}

function openBatchShip() {
  batchRows.value = orders.value
    .filter((order) => selectedIds.value.includes(order.id))
    .map((order) => ({
      orderId: order.id,
      orderNo: order.orderNo,
      carrier: '',
      trackingNo: ''
    }))
  batchVisible.value = true
}

async function submitBatchShip() {
  for (const row of batchRows.value) {
    if (!row.carrier) {
      ElMessage.warning(`订单 ${row.orderNo} 请选择快递公司`)
      return
    }
    if (!/^[A-Za-z0-9-]{6,40}$/.test(row.trackingNo.trim())) {
      ElMessage.warning(`订单 ${row.orderNo} 的运单号格式不正确`)
      return
    }
  }

  batchSaving.value = true
  try {
    await batchShipOrders({
      items: batchRows.value.map((row) => ({
        orderId: row.orderId,
        carrier: row.carrier,
        trackingNo: row.trackingNo.trim()
      }))
    })
    ElMessage.success('批量发货成功')
    batchVisible.value = false
    clearSelection()
    await fetchOrders()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    batchSaving.value = false
  }
}

function openShip(order) {
  shipOrderRow.value = order
  shipForm.carrier = ''
  shipForm.trackingNo = ''
  shipVisible.value = true
  shipFormRef.value?.clearValidate()
}

async function cancelOrder(order) {
  try {
    await ElMessageBox.confirm(
      `确定取消订单「${order.orderNo}」吗？取消后实付金额 ¥${order.payableAmount} 将原路退回买家余额。`,
      '取消订单',
      { type: 'warning', confirmButtonText: '确定取消', cancelButtonText: '再想想' }
    )
  } catch (e) {
    return
  }
  try {
    await cancelMerchantOrder(order.id)
    ElMessage.success('订单已取消，款项已退回买家')
    clearSelection()
    await fetchOrders()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function submitShip() {
  const valid = await shipFormRef.value.validate().catch(() => false)
  if (!valid) return

  shipping.value = true
  try {
    await shipOrder(shipOrderRow.value.id, { ...shipForm })
    ElMessage.success('发货成功')
    shipVisible.value = false
    await fetchOrders()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    shipping.value = false
  }
}
</script>

<template>
  <div class="merchant-orders">
    <div class="page-head">
      <div class="head-left">
        <h1>订单管理</h1>
        <span v-if="total" class="head-count">共 {{ total }} 笔订单</span>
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

    <div v-if="loading" class="order-list">
      <div v-for="n in 3" :key="n" class="panel order-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-item" />
        <div class="sk sk-line w30" />
      </div>
    </div>

    <div v-else-if="orders.length" class="order-list">
      <div v-if="selectedIds.length" class="batch-bar">
        <span>已选择 {{ selectedIds.length }} 单</span>
        <div class="batch-actions">
          <el-button type="primary" size="small" @click="openBatchShip">批量发货</el-button>
          <el-button size="small" @click="clearSelection">取消选择</el-button>
        </div>
      </div>

      <div v-for="order in orders" :key="order.id" class="panel order-card">
        <div class="order-head">
          <el-checkbox
            v-if="order.status === 1"
            class="order-check"
            :model-value="selectedIds.includes(order.id)"
            @change="toggleSelect(order)"
          />
          <div class="order-meta">
            <span class="order-no">订单号 {{ order.orderNo }}</span>
            <span class="order-date">{{ formatDate(order.createAt) }}</span>
          </div>
          <span class="status-tag" :class="`status-${order.status}`">
            {{ order.statusText }}
          </span>
        </div>

        <div class="order-items">
          <div v-for="item in order.items || []" :key="item.id" class="order-item">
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
            <div class="item-price">
              <span>¥{{ item.price }}</span>
              <span class="item-qty">× {{ item.quantity }}</span>
            </div>
          </div>
        </div>

        <div class="order-foot">
          <div class="foot-left">
            <span>共 {{ itemCount(order) }} 件</span>
            <span class="foot-amount">实付 <i>¥</i>{{ order.payableAmount }}</span>
          </div>
          <div class="foot-actions">
            <button type="button" class="btn btn-ghost" @click="openDetail(order)">
              查看详情
            </button>
            <button
              v-if="order.status === 1"
              type="button"
              class="btn btn-ghost btn-danger"
              @click="cancelOrder(order)"
            >
              取消订单
            </button>
            <button
              v-if="order.status === 1"
              type="button"
              class="btn btn-primary"
              @click="openShip(order)"
            >
              发货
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
      <el-empty :description="status === null ? '暂无订单' : '该状态下暂无订单'" />
    </div>

    <!-- 订单详情 -->
    <el-dialog v-model="detailVisible" title="订单详情" width="640px" append-to-body>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="orderDetail">
          <div class="detail-status">
            <span class="detail-status-text">{{ orderDetail.statusText }}</span>
            <span class="detail-order-no">订单号：{{ orderDetail.orderNo }}</span>
            <span class="detail-create">{{ formatDate(orderDetail.createAt) }}</span>
          </div>

          <div class="detail-section">
            <div class="detail-label">收货信息</div>
            <div v-if="orderDetail.receiver" class="receiver">
              <span class="receiver-name">{{ orderDetail.receiver.name }}</span>
              <span class="receiver-phone">{{ orderDetail.receiver.phone }}</span>
              <p class="receiver-address">{{ orderDetail.receiver.address }}</p>
            </div>
          </div>

          <div class="detail-section">
            <div class="detail-label">商品清单</div>
            <div v-for="item in orderDetail.items || []" :key="item.id" class="detail-item">
              <span class="detail-item-title">{{ item.title }}</span>
              <span class="detail-item-specs">{{ item.specs || '默认规格' }}</span>
              <span class="detail-item-qty">× {{ item.quantity }}</span>
              <span class="detail-item-amount">¥{{ item.amount }}</span>
            </div>
          </div>

          <div class="detail-section">
            <div class="detail-label">金额</div>
            <div class="detail-amount-row">
              <span>商品金额</span>
              <span>¥{{ orderDetail.totalAmount }}</span>
            </div>
            <div class="detail-amount-row">
              <span>实付金额</span>
              <span class="payable">¥{{ orderDetail.payableAmount }}</span>
            </div>
          </div>

          <div v-if="shipment && shipment.shipmentId" class="detail-section">
            <div class="detail-label">物流信息</div>
            <div v-if="shipment.trackingNo" class="logistics-meta">
              <span>{{ shipment.carrier || '快递' }}</span>
              <span>运单号：{{ shipment.trackingNo }}</span>
              <span v-if="shipment.statusText" class="logistics-status">
                {{ shipment.statusText }}
              </span>
            </div>
            <el-timeline v-if="shipment.steps?.length" class="logistics-timeline">
              <el-timeline-item
                v-for="(step, index) in shipment.steps"
                :key="`${step.time}-${index}`"
                :timestamp="formatDate(step.time)"
                placement="top"
                :type="index === 0 ? 'primary' : ''"
              >
                <span :class="{ 'latest-step': index === 0 }">{{ step.desc }}</span>
              </el-timeline-item>
            </el-timeline>
            <div v-else class="muted">暂无物流轨迹</div>
          </div>

          <div
            v-else-if="orderDetail.shipVO?.trackingNo"
            class="detail-section"
          >
            <div class="detail-label">物流</div>
            <div class="detail-amount-row">
              <span>运单号</span>
              <span>{{ orderDetail.shipVO.trackingNo }}</span>
            </div>
          </div>
        </template>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 发货 -->
    <el-dialog v-model="shipVisible" title="订单发货" width="420px" append-to-body>
      <el-form ref="shipFormRef" :model="shipForm" :rules="shipRules" label-position="top">
        <el-form-item label="快递公司" prop="carrier">
          <el-select
            v-model="shipForm.carrier"
            placeholder="请选择快递公司"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="item in companies"
              :key="item.code"
              :label="item.name"
              :value="item.name"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="运单号" prop="trackingNo">
          <el-input v-model="shipForm.trackingNo" maxlength="40" placeholder="请输入运单号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="shipVisible = false">取消</el-button>
        <el-button type="primary" :loading="shipping" @click="submitShip">确认发货</el-button>
      </template>
    </el-dialog>
    <!-- 批量发货 -->
    <el-dialog v-model="batchVisible" title="批量发货" width="760px" append-to-body>
      <el-table :data="batchRows" size="small" max-height="420">
        <el-table-column prop="orderNo" label="订单号" min-width="180" />
        <el-table-column label="快递公司" width="190">
          <template #default="{ row }">
            <el-select
              v-model="row.carrier"
              placeholder="请选择"
              filterable
              style="width: 100%"
            >
              <el-option
                v-for="item in companies"
                :key="item.code"
                :label="item.name"
                :value="item.name"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="运单号" min-width="200">
          <template #default="{ row }">
            <el-input v-model="row.trackingNo" maxlength="40" placeholder="请输入运单号" />
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="batchVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchSaving" @click="submitBatchShip">
          确认发货（{{ batchRows.length }}）
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.merchant-orders {
  width: 100%;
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

.order-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.order-card {
  overflow: hidden;
}

.order-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 20px;
  background: var(--color-bg);
  border-bottom: 1px dashed var(--color-separator);
}

.order-meta {
  display: flex;
  align-items: baseline;
  gap: 14px;
  flex-wrap: wrap;
  min-width: 0;
}

.order-no {
  font-size: 13px;
  color: #555;
  font-weight: 500;
}

.order-date {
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
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.status-1 {
  background: var(--color-warning-tint);
  color: var(--color-warning);
}

.status-2 {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.status-3 {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.status-4,
.status-5 {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.order-items {
  padding: 6px 20px;
}

.order-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 0;
}

.order-item + .order-item {
  border-top: 1px solid #f8f8f8;
}

.item-thumb {
  width: 64px;
  height: 64px;
  flex-shrink: 0;
  border-radius: 9px;
  overflow: hidden;
  background: var(--color-bg);
  border: 1px solid var(--color-separator);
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
  color: var(--color-label-tertiary);
  font-size: 11px;
  background: var(--color-bg);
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
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 12px;
}

.item-price {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  font-size: 14px;
  color: #444;
}

.item-qty {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.order-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 13px 20px;
  border-top: 1px dashed var(--color-separator);
  flex-wrap: wrap;
}

.foot-left {
  display: flex;
  align-items: baseline;
  gap: 16px;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.foot-amount {
  font-size: 14px;
  color: var(--color-brand);
  font-weight: 600;
}

.foot-amount i {
  font-style: normal;
  font-size: 12px;
  margin-right: 2px;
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
  border-color: var(--color-separator);
  background: #fff;
  color: #666;
}

.btn-ghost:hover {
  border-color: var(--color-brand-tint);
  color: var(--color-brand);
}

.btn-danger {
  color: var(--color-brand);
}

.btn-danger:hover {
  border-color: var(--color-brand);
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
  margin-top: 20px;
  display: flex;
  justify-content: center;
}

.empty-panel {
  padding: 48px 0;
}

.detail-body {
  min-height: 160px;
}

.detail-status {
  display: flex;
  align-items: baseline;
  gap: 14px;
  flex-wrap: wrap;
  padding: 12px 16px;
  margin-bottom: 16px;
  border-radius: 10px;
  background: var(--color-bg);
}

.detail-status-text {
  color: var(--color-brand);
  font-size: 16px;
  font-weight: 600;
}

.detail-order-no {
  font-size: 13px;
  color: #666;
}

.detail-create {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.detail-section {
  margin-bottom: 16px;
}

.detail-label {
  margin-bottom: 8px;
  font-size: 13px;
  font-weight: 600;
  color: #333;
}

.receiver-name {
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.receiver-phone {
  margin-left: 10px;
  font-size: 13px;
  color: #777;
}

.receiver-address {
  margin: 6px 0 0;
  font-size: 13px;
  color: #666;
}

.detail-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 0;
  border-bottom: 1px solid #f8f8f8;
  font-size: 13px;
}

.detail-item-title {
  flex: 1;
  min-width: 0;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-item-specs {
  color: var(--color-label-secondary);
}

.detail-item-qty {
  color: #999;
}

.detail-item-amount {
  width: 90px;
  text-align: right;
  color: var(--color-brand);
  font-weight: 600;
}

.detail-amount-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 6px 0;
  font-size: 13px;
  color: #666;
}

.payable {
  color: var(--color-brand);
  font-size: 18px;
  font-weight: 700;
}

/* 骨架屏 */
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

.sk-item {
  height: 64px;
  border-radius: 9px;
  margin-bottom: 16px;
}

.w40 {
  width: 40%;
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

.order-check {
  flex-shrink: 0;
}

.order-meta {
  margin-right: auto;
}

.batch-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 16px;
  background: #fff7f5;
  border: 1px solid #ffe0d6;
  border-radius: 12px;
  color: var(--color-brand);
  font-size: 14px;
}

.batch-actions {
  display: flex;
  gap: 8px;
}

.logistics-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 10px;
  color: #666;
  font-size: 13px;
}

.logistics-status {
  color: var(--color-brand);
}

.logistics-timeline {
  padding-left: 4px;
}

.latest-step {
  color: #222;
  font-weight: 600;
}

.muted {
  color: #999;
  font-size: 13px;
}

@media (max-width: 768px) {
  .order-head,
  .order-foot {
    padding: 12px 14px;
  }

  .order-items {
    padding: 4px 14px;
  }

  .order-foot {
    align-items: flex-start;
    flex-direction: column;
  }

  .foot-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
