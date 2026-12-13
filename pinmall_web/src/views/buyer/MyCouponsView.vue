<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getMyCoupons } from '@/api/coupon'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const pageSize = 10

const statusTabs = [
  { label: '未使用', value: 0 },
  { label: '已使用', value: 1 },
  { label: '已过期', value: 2 }
]

const status = computed(() => {
  const raw = route.query.status
  if (raw === undefined || raw === '') return 0
  return Number(raw)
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
  updateQuery({ status: value, page: 1 })
}

function handlePageChange(current) {
  updateQuery({ page: current })
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 10)
}

function isDiscount(coupon) {
  return coupon.type === 2
}

function couponValue(coupon) {
  if (isDiscount(coupon)) {
    const rate = Number(coupon.discountRate)
    return Number.isFinite(rate) ? `${(rate * 10).toFixed(1)}折` : '-'
  }
  return `¥${coupon.discountAmount}`
}

function couponCondition(coupon) {
  const amount = Number(coupon.conditionAmount)
  return amount > 0 ? `满${coupon.conditionAmount}元可用` : '无门槛'
}

const statusText = { 0: '未使用', 1: '已使用', 2: '已过期' }

async function fetchList() {
  loading.value = true
  try {
    const data = await getMyCoupons({
      status: status.value,
      page: page.value,
      size: pageSize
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

watch(() => route.query, fetchList, { immediate: true })
</script>

<template>
  <div class="my-coupons">
    <header class="page-head">
      <div class="head-left">
        <h1>我的优惠券</h1>
        <p class="page-subtitle">{{ total ? `共 ${total} 张` : '管理你的优惠券' }}</p>
      </div>
      <router-link to="/coupons" class="more-link">去领券中心</router-link>
    </header>

    <div class="segmented" role="tablist" aria-label="优惠券状态">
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

    <div v-if="loading" class="coupon-grid">
      <div v-for="n in 4" :key="n" class="coupon-card skeleton-card">
        <div class="sk sk-line w60" />
        <div class="sk sk-line w40" />
      </div>
    </div>

    <div v-else-if="list.length" class="coupon-grid">
      <article
        v-for="(coupon, index) in list"
        :key="coupon.id"
        class="coupon-card"
        :class="{ disabled: coupon.status !== 0 }"
        :style="{ animationDelay: `${index * 30}ms` }"
      >
        <div class="card-left">
          <span class="coupon-value">{{ couponValue(coupon) }}</span>
          <span class="coupon-condition">{{ couponCondition(coupon) }}</span>
        </div>
        <div class="card-right">
          <div class="card-top">
            <span class="coupon-title">{{ coupon.title }}</span>
            <span class="status-tag" :class="`status-${coupon.status}`">
              {{ statusText[coupon.status] || '未知' }}
            </span>
          </div>
          <span class="coupon-type">
            {{ isDiscount(coupon) ? '折扣券' : '满减券' }}
          </span>
          <span class="coupon-expire">有效期至 {{ formatDate(coupon.validTo) }}</span>
          <router-link v-if="coupon.status === 0" to="/products" class="use-link">
            去使用
          </router-link>
        </div>
      </article>

      <div v-if="total > pageSize" class="pager">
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
      <el-empty :description="`暂无${statusTabs.find((t) => t.value === status)?.label || ''}的优惠券`">
        <router-link to="/coupons">
          <el-button type="danger" round>去领券</el-button>
        </router-link>
      </el-empty>
    </div>
  </div>
</template>

<style scoped>
.my-coupons {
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

.more-link {
  font-size: 15px;
  color: var(--color-brand);
}

.segmented {
  display: inline-flex;
  gap: 3px;
  margin-top: var(--space-4);
  padding: 3px;
  border-radius: 10px;
  background: #e3e3e8;
}

.segment {
  height: 32px;
  padding: 0 16px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 14px;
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

.coupon-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.coupon-card {
  display: flex;
  overflow: hidden;
  border-radius: var(--radius-card);
  background: var(--color-surface);
  animation: rise var(--motion-base) var(--ease-out) backwards;
  transition: transform var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) var(--ease-out);
}

.coupon-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.08);
}

.coupon-card.disabled {
  opacity: 0.62;
}

.card-left {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  width: 120px;
  flex-shrink: 0;
  padding: var(--space-4) var(--space-2);
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.coupon-card.disabled .card-left {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.coupon-value {
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.5px;
}

.coupon-condition {
  font-size: 12px;
  opacity: 0.85;
}

.card-right {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: var(--space-4);
}

.card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
}

.coupon-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.status-tag {
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.status-0 {
  background: rgba(255, 59, 48, 0.1);
  color: var(--color-brand);
}

.coupon-type {
  align-self: flex-start;
  padding: 1px 8px;
  border-radius: 6px;
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
  font-size: 11px;
}

.coupon-expire {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.use-link {
  margin-top: var(--space-2);
  font-size: 14px;
  color: var(--color-brand);
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.pager {
  grid-column: 1 / -1;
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
  display: block;
  padding: var(--space-4);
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

  .coupon-grid {
    grid-template-columns: 1fr;
  }

  .card-left {
    width: 104px;
  }
}
</style>
