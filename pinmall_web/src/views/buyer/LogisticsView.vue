<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOrderDetail, getShipment, receiveOrder } from '@/api/order'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const shipment = ref(null)
const order = ref(null)
const receiving = ref(false)

const steps = computed(() =>
  [...(shipment.value?.steps || [])].sort((a, b) =>
    String(b.time || '').localeCompare(String(a.time || ''))
  )
)

const canReceive = computed(
  () => Boolean(shipment.value?.canReceive) && order.value?.status === 2
)

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

async function fetchData() {
  loading.value = true
  shipment.value = null
  order.value = null
  try {
    const [ship, detail] = await Promise.all([
      getShipment(route.params.id).catch(() => null),
      getOrderDetail(route.params.id).catch(() => null)
    ])
    shipment.value = ship
    order.value = detail
  } finally {
    loading.value = false
  }
}

async function handleReceive() {
  try {
    await ElMessageBox.confirm('确认已经收到商品了吗？', '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  receiving.value = true
  try {
    await receiveOrder(route.params.id)
    ElMessage.success('确认收货成功')
    await fetchData()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    receiving.value = false
  }
}

watch(() => route.params.id, fetchData, { immediate: true })
</script>

<template>
  <div class="logistics-page">
    <el-breadcrumb separator="/" class="breadcrumb">
      <el-breadcrumb-item :to="{ path: '/orders' }">我的订单</el-breadcrumb-item>
      <el-breadcrumb-item :to="{ path: `/orders/${route.params.id}` }">订单详情</el-breadcrumb-item>
      <el-breadcrumb-item>物流轨迹</el-breadcrumb-item>
    </el-breadcrumb>

    <div v-if="loading" class="panel loading-panel">
      <div class="sk sk-line w40" />
      <div class="sk sk-line w70" />
      <div class="sk sk-block" />
    </div>

    <template v-else-if="order">
      <div class="panel status-card" :class="shipment ? 'has-shipment' : 'no-shipment'">
        <div class="status-main">
          <h1>{{ shipment?.statusText || '待发货' }}</h1>
          <p v-if="shipment?.trackingNo" class="tracking-line">
            {{ shipment?.carrier || '快递' }} · 运单号 {{ shipment.trackingNo }}
          </p>
          <p v-else class="tracking-line">商家正在备货，暂无物流单号</p>
        </div>
        <div class="status-side">
          <span class="order-no">订单号 {{ order.orderNo }}</span>
          <span v-if="shipment?.shippedAt" class="ship-time">
            发货时间 {{ formatDate(shipment.shippedAt) }}
          </span>
        </div>
      </div>

      <div class="panel section-card">
        <div class="section-head">物流轨迹</div>
        <el-timeline v-if="steps.length" class="timeline">
          <el-timeline-item
            v-for="(step, index) in steps"
            :key="`${step.time}-${index}`"
            :timestamp="formatDate(step.time)"
            placement="top"
            :type="index === 0 ? 'primary' : ''"
          >
            <span :class="{ 'latest-step': index === 0 }">{{ step.desc }}</span>
          </el-timeline-item>
        </el-timeline>
        <div v-else class="timeline-empty">暂无物流轨迹，发货后将在这里展示</div>
      </div>

      <div class="panel section-card">
        <div class="section-head">收货信息</div>
        <div v-if="order.receiver" class="receiver">
          <span class="receiver-name">{{ order.receiver.name }}</span>
          <span class="receiver-phone">{{ order.receiver.phone }}</span>
          <p class="receiver-address">{{ order.receiver.address }}</p>
        </div>
        <div v-else class="muted">暂无收货信息</div>
      </div>

      <div class="actions">
        <button type="button" class="action-btn ghost" @click="router.push(`/orders/${route.params.id}`)">
          返回订单详情
        </button>
        <button
          v-if="canReceive"
          type="button"
          class="action-btn primary"
          :disabled="receiving"
          @click="handleReceive"
        >
          {{ receiving ? '处理中…' : '确认收货' }}
        </button>
      </div>
    </template>

    <div v-else class="panel empty-panel">
      <el-empty description="订单不存在或无权查看">
        <router-link to="/orders">
          <el-button type="danger" round>返回订单列表</el-button>
        </router-link>
      </el-empty>
    </div>
  </div>
</template>

<style scoped>
.logistics-page {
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

.status-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 22px 26px;
  margin-bottom: 16px;
  color: #fff;
  border: none;
}

.status-card.has-shipment {
  background: linear-gradient(120deg, #5b9dff, #2f6fed);
}

.status-card.no-shipment {
  background: linear-gradient(120deg, #b6bac2, #8c9099);
}

.status-main h1 {
  margin: 0;
  font-size: 24px;
}

.tracking-line {
  margin: 10px 0 0;
  font-size: 13px;
  opacity: 0.92;
}

.status-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
  font-size: 12px;
  opacity: 0.9;
  flex-shrink: 0;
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
  background: linear-gradient(180deg, #5b9dff, #2f6fed);
}

.timeline {
  padding: 4px 4px 0;
}

.latest-step {
  color: #2f6fed;
  font-weight: 500;
}

.timeline-empty {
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

.muted {
  color: #909399;
  font-size: 13px;
}

.actions {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
}

.action-btn {
  height: 36px;
  padding: 0 22px;
  border-radius: 999px;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.action-btn.ghost {
  border: 1px solid #e8e8e8;
  background: #fff;
  color: #666;
}

.action-btn.ghost:hover {
  border-color: #9cc2ff;
  color: #2f6fed;
}

.action-btn.primary {
  border: none;
  background: linear-gradient(135deg, #5b9dff, #2f6fed);
  color: #fff;
  font-weight: 500;
  box-shadow: 0 6px 14px rgba(47, 111, 237, 0.24);
}

.action-btn.primary:disabled {
  opacity: 0.7;
  cursor: not-allowed;
}

.empty-panel {
  padding: 48px 0;
}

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
  margin-bottom: 16px;
}

.sk-block {
  height: 160px;
  border-radius: 12px;
}

.w40 {
  width: 40%;
}

.w70 {
  width: 70%;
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
  .status-card {
    flex-direction: column;
    align-items: flex-start;
  }

  .status-side {
    align-items: flex-start;
  }
}
</style>
