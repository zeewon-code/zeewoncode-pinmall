<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOrders, payOrder, cancelOrder, receiveOrder } from '@/api/order'
import { addCart } from '@/api/cart'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const orders = ref([])
const total = ref(0)
const brokenImages = ref(new Set())
const pageSize = 5
const now = ref(Date.now())
let countdownTimer = null

onMounted(() => {
  countdownTimer = setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onUnmounted(() => {
  if (countdownTimer) clearInterval(countdownTimer)
})

function countdownText(order) {
  if (!order?.payExpireTime) return ''
  const end = new Date(order.payExpireTime).getTime()
  const diff = end - now.value
  if (!Number.isFinite(end)) return ''
  if (diff <= 0) return '已超时'
  const totalSeconds = Math.floor(diff / 1000)
  const minutes = Math.floor(totalSeconds / 60)
  const seconds = totalSeconds % 60
  return `剩余 ${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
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
    const data = await getOrders({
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

watch(() => route.query, fetchOrders, { immediate: true })

function markBroken(id) {
  brokenImages.value.add(id)
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function itemCount(order) {
  return (order.items || []).reduce((sum, item) => sum + (item.quantity || 0), 0)
}

function goDetail(order) {
  router.push(`/orders/${order.id}`)
}

function goRefund(order) {
  router.push({ path: `/orders/${order.id}`, query: { refund: 1 } })
}

async function handleRebuy(order) {
  const items = (order.items || []).filter((item) => item.skuId)
  if (!items.length) {
    ElMessage.warning('该订单商品暂不支持再次购买')
    return
  }
  try {
    for (const item of items) {
      await addCart({ skuId: item.skuId, quantity: item.quantity })
    }
    ElMessage.success('已加入购物车')
    router.push('/cart')
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handlePay(order) {
  try {
    await ElMessageBox.confirm(
      `将使用账户余额支付 ¥${order.payableAmount}，确定支付吗？`,
      '余额支付',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    await payOrder(order.id)
    ElMessage.success('支付成功')
    await fetchOrders()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handleCancel(order) {
  try {
    await ElMessageBox.confirm('确定取消该订单吗？取消后库存会释放。', '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await cancelOrder(order.id)
    ElMessage.success('订单已取消')
    await fetchOrders()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handleReceive(order) {
  try {
    await ElMessageBox.confirm('确认已经收到商品了吗？', '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await receiveOrder(order.id)
    ElMessage.success('确认收货成功')
    await fetchOrders()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}
</script>

<template>
  <div class="order-list-page">
    <header class="page-head">
      <div class="head-left">
        <h1>我的订单</h1>
        <p class="page-subtitle">
          <span v-if="total">共 {{ total }} 笔订单</span>
          <span v-else>查看全部消费记录</span>
        </p>
      </div>
      <div class="head-right">
        <router-link to="/orders/unreviewed" class="head-link">待评价</router-link>
        <router-link to="/orders/refunds" class="head-link">退款/售后</router-link>
        <router-link to="/products" class="head-link">继续购物</router-link>
      </div>
    </header>

    <div class="segmented" role="tablist" aria-label="订单状态">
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
      <div v-for="n in 3" :key="n" class="panel order-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-item" />
        <div class="sk sk-line w30" />
      </div>
    </div>

    <div v-else-if="orders.length" class="order-list">
      <article v-for="order in orders" :key="order.id" class="panel order-card">
        <div class="order-head">
          <div class="order-meta">
            <span class="order-no">{{ order.orderNo }}</span>
            <span class="order-date">{{ formatDate(order.createAt) }}</span>
          </div>
          <div class="order-head-right">
            <span v-if="order.status === 0" class="pay-countdown">{{ countdownText(order) }}</span>
            <span class="status-tag" :class="`status-${order.status}`">
              {{ order.statusText }}
            </span>
          </div>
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
              <span class="item-specs">{{ item.specs || '默认规格' }}</span>
            </div>
            <div class="item-price">
              <span class="price">¥{{ item.price }}</span>
              <span class="item-qty">× {{ item.quantity }}</span>
            </div>
          </div>
        </div>

        <div class="order-foot">
          <div class="foot-left">
            <span class="foot-count">共 {{ itemCount(order) }} 件</span>
            <span class="foot-amount">实付 <i>¥</i>{{ order.payableAmount }}</span>
          </div>
          <div class="foot-actions">
            <button type="button" class="btn btn-ghost" @click="goDetail(order)">
              查看详情
            </button>
            <button
              v-if="order.status === 2 || order.status === 3"
              type="button"
              class="btn btn-ghost"
              @click="router.push(`/orders/${order.id}/logistics`)"
            >
              物流
            </button>
            <template v-if="order.status === 0">
              <button type="button" class="btn btn-plain" @click="handleCancel(order)">
                取消订单
              </button>
              <button type="button" class="btn btn-primary" @click="handlePay(order)">
                去支付
              </button>
            </template>
            <template v-else-if="order.status === 1 || order.status === 6">
              <button type="button" class="btn btn-plain" @click="goRefund(order)">
                申请退款
              </button>
            </template>
            <template v-else-if="order.status === 2">
              <button type="button" class="btn btn-primary" @click="handleReceive(order)">
                确认收货
              </button>
            </template>
            <template v-else-if="order.status === 3">
              <button v-if="order.reviewed" type="button" class="btn btn-ghost" disabled>
                已评价
              </button>
              <button v-else type="button" class="btn btn-plain" @click="router.push('/orders/unreviewed')">
                去评价
              </button>
            </template>
            <button
              v-if="order.status >= 3"
              type="button"
              class="btn btn-ghost"
              @click="handleRebuy(order)"
            >
              再次购买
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
      <el-empty :description="status === null ? '还没有订单' : '该状态下暂无订单'">
        <router-link to="/products">
          <el-button type="danger" round>去逛逛</el-button>
        </router-link>
      </el-empty>
    </div>
  </div>
</template>

<style scoped>
.order-list-page {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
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

.head-right {
  display: flex;
  gap: var(--space-4);
}

.head-link {
  font-size: 15px;
  color: var(--color-brand);
}

/* iOS 分段控件 */
.segmented {
  display: flex;
  gap: 3px;
  margin-top: var(--space-4);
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
.order-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.order-card {
  padding: var(--space-4) var(--space-5);
  animation: rise var(--motion-base) var(--ease-out) backwards;
}

.order-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  padding-bottom: var(--space-3);
  border-bottom: 1px solid var(--color-separator);
}

.order-meta {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
  min-width: 0;
}

.order-no {
  font-size: 13px;
  color: var(--color-label-secondary);
  font-variant-numeric: tabular-nums;
}

.order-date {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.order-head-right {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.pay-countdown {
  font-size: 12px;
  color: #c86a00;
  font-variant-numeric: tabular-nums;
}

.status-tag {
  padding: 3px 10px;
  border-radius: var(--radius-pill);
  font-size: 12px;
  font-weight: 600;
}

.status-0,
.status-6 {
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
}

.status-1,
.status-2 {
  background: rgba(0, 122, 255, 0.12);
  color: #0062cc;
}

.status-3 {
  background: rgba(52, 199, 89, 0.14);
  color: #1f9d63;
}

.status-4,
.status-5 {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.order-items {
  padding: var(--space-2) 0;
}

.order-item {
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
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
  flex-shrink: 0;
}

.item-price .price {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
}

.item-qty {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.order-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-separator);
}

.foot-left {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
}

.foot-count {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.foot-amount {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.foot-amount i {
  font-style: normal;
  font-size: 12px;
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

.btn-ghost {
  background: var(--color-bg);
  color: var(--color-label);
}

.btn-ghost:hover:not(:disabled) {
  background: #e9e9ee;
}

.btn-ghost:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.btn-plain {
  background: transparent;
  color: var(--color-label-secondary);
}

.btn-plain:hover {
  color: var(--color-brand);
}

.btn-primary {
  background: var(--color-brand);
  color: #fff;
  font-weight: 600;
}

.btn-primary:hover {
  opacity: 0.9;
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
  margin-bottom: var(--space-3);
}

.sk-item {
  height: 64px;
  margin-bottom: var(--space-3);
  border-radius: 12px;
}

.w40 {
  width: 40%;
}

.w30 {
  width: 30%;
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

  .head-right {
    width: 100%;
    gap: var(--space-3);
  }

  .order-card {
    padding: var(--space-3) var(--space-4);
  }

  .foot-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
