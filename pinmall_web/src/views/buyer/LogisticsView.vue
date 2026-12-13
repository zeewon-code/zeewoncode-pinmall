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
    <router-link :to="`/orders/${route.params.id}`" class="back-link">
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
      订单详情
    </router-link>

    <div v-if="loading" class="panel loading-panel">
      <div class="sk sk-line w40" />
      <div class="sk sk-line w70" />
      <div class="sk sk-block" />
    </div>

    <template v-else-if="order">
      <section class="panel status-card" :class="shipment ? 'has-shipment' : 'no-shipment'">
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
      </section>

      <section class="panel section-card">
        <div class="section-head">物流轨迹</div>
        <div v-if="steps.length" class="timeline">
          <div
            v-for="(step, index) in steps"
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
        <div v-else class="timeline-empty">暂无物流轨迹，发货后将在这里展示</div>
      </section>

      <section class="panel section-card">
        <div class="section-head">收货信息</div>
        <div v-if="order.receiver" class="receiver">
          <span class="receiver-name">{{ order.receiver.name }}</span>
          <span class="receiver-phone">{{ order.receiver.phone }}</span>
          <p class="receiver-address">{{ order.receiver.address }}</p>
        </div>
        <div v-else class="muted">暂无收货信息</div>
      </section>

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

.status-card {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
  padding: var(--space-5);
}

.status-card.has-shipment {
  background: linear-gradient(180deg, rgba(0, 122, 255, 0.09), var(--color-surface) 70%);
}

.status-main h1 {
  margin: 0;
  font-size: 26px;
  line-height: 1.2;
  font-weight: 700;
  letter-spacing: -0.4px;
  color: var(--color-label);
}

.tracking-line {
  margin: var(--space-2) 0 0;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.status-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  font-size: 12px;
  color: var(--color-label-tertiary);
  font-variant-numeric: tabular-nums;
}

.section-card {
  margin-top: var(--space-4);
  padding: var(--space-5);
}

.section-head {
  margin-bottom: var(--space-4);
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.2px;
  color: var(--color-label);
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

.timeline-empty {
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

.actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-2);
  margin-top: var(--space-4);
}

.action-btn {
  height: 40px;
  padding: 0 18px;
  border: none;
  border-radius: var(--radius-pill);
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.action-btn.ghost {
  background: var(--color-surface);
  color: var(--color-label);
}

.action-btn.ghost:hover {
  background: #e9e9ee;
}

.action-btn.primary {
  background: var(--color-brand);
  color: #fff;
  font-weight: 600;
}

.action-btn.primary:hover:not(:disabled) {
  opacity: 0.9;
}

.action-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.empty-panel {
  padding: 48px 0;
}

.loading-panel {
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
  border-radius: 12px;
}

.w40 {
  width: 40%;
}

.w70 {
  width: 70%;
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
  .status-card {
    padding: var(--space-4);
  }

  .status-main h1 {
    font-size: 22px;
  }

  .status-side {
    align-items: flex-start;
  }

  .section-card {
    padding: var(--space-4);
  }

  .actions {
    flex-direction: column;
  }

  .action-btn {
    width: 100%;
  }
}
</style>
