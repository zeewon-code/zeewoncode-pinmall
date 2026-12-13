<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCoupons, claimCoupon } from '@/api/coupon'
import { useNotificationStore } from '@/stores/notification'

const router = useRouter()
const notificationStore = useNotificationStore()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(12)
const claimingId = ref(null)
const claimedIds = ref(new Set())

const typeTabs = [
  { label: '全部', value: null },
  { label: '满减券', value: 1 },
  { label: '折扣券', value: 2 }
]
const activeType = ref(null)

const filteredList = computed(() => {
  if (activeType.value === null) return list.value
  return list.value.filter((item) => item.type === activeType.value)
})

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

function claimText(coupon) {
  if (claimedIds.value.has(coupon.id)) return '已领取'
  if (Number(coupon.remain) <= 0) return '已抢光'
  return '立即领取'
}

function disabled(coupon) {
  return claimedIds.value.has(coupon.id) || Number(coupon.remain) <= 0
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getCoupons({ page: page.value, size: size.value })
    list.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function changeType(value) {
  activeType.value = value
}

async function handleClaim(coupon) {
  if (disabled(coupon)) return
  claimingId.value = coupon.id
  try {
    await claimCoupon(coupon.id)
    claimedIds.value.add(coupon.id)
    ElMessage.success('领取成功，可在「我的优惠券」查看')
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    claimingId.value = null
  }
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

fetchList()
notificationStore.fetchUnreadCount()
</script>

<template>
  <div class="coupon-center">
    <header class="page-head">
      <h1>优惠券中心</h1>
      <p class="page-subtitle">满减券直接抵扣 · 折扣券按比例优惠</p>
    </header>

    <div class="toolbar">
      <div class="segmented" role="tablist" aria-label="优惠券类型">
        <button
          v-for="tab in typeTabs"
          :key="tab.label"
          type="button"
          role="tab"
          class="segment"
          :aria-selected="activeType === tab.value"
          :class="{ active: activeType === tab.value }"
          @click="changeType(tab.value)"
        >
          {{ tab.label }}
        </button>
      </div>
      <router-link to="/my-coupons" class="my-link">我的优惠券</router-link>
    </div>

    <p v-if="total" class="total-tip">共 {{ total }} 张可领</p>

    <div v-if="loading" class="coupon-grid">
      <div v-for="n in 6" :key="n" class="coupon-card skeleton-card">
        <div class="sk sk-line w60" />
        <div class="sk sk-line w40" />
        <div class="sk sk-line w80" />
      </div>
    </div>

    <div v-else-if="filteredList.length" class="coupon-grid">
      <article
        v-for="(coupon, index) in filteredList"
        :key="coupon.id"
        class="coupon-card"
        :style="{ animationDelay: `${index * 30}ms` }"
      >
        <div class="card-left">
          <span class="coupon-value">{{ couponValue(coupon) }}</span>
          <span class="coupon-condition">{{ couponCondition(coupon) }}</span>
        </div>
        <div class="card-right">
          <div class="card-top">
            <span class="coupon-type" :class="isDiscount(coupon) ? 'discount' : 'reduce'">
              {{ isDiscount(coupon) ? '折扣券' : '满减券' }}
            </span>
            <span class="coupon-remain">{{ coupon.remain }} / {{ coupon.issued + coupon.remain }} 张</span>
          </div>
          <span class="coupon-title">{{ coupon.title }}</span>
          <span class="coupon-expire">有效期至 {{ formatDate(coupon.validTo) }}</span>
          <button
            type="button"
            class="claim-btn"
            :class="{ claimed: disabled(coupon) }"
            :disabled="disabled(coupon)"
            @click="handleClaim(coupon)"
          >
            {{ claimingId === coupon.id ? '领取中…' : claimText(coupon) }}
          </button>
        </div>
      </article>

      <div v-if="total > size" class="pager">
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
      <el-empty description="暂无可领取的优惠券">
        <el-button type="danger" round @click="router.push('/products')">去逛逛商品</el-button>
      </el-empty>
    </div>
  </div>
</template>

<style scoped>
.coupon-center {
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

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  margin-top: var(--space-4);
}

.segmented {
  display: inline-flex;
  gap: 3px;
  padding: 3px;
  border-radius: 10px;
  background: #e3e3e8;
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

.my-link {
  font-size: 15px;
  color: var(--color-brand);
}

.total-tip {
  margin: var(--space-3) 0 0;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.coupon-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
  margin-top: var(--space-3);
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

.coupon-type {
  padding: 1px 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
}

.coupon-type.reduce {
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
}

.coupon-type.discount {
  background: rgba(0, 122, 255, 0.12);
  color: #0062cc;
}

.coupon-remain {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.coupon-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.coupon-expire {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.claim-btn {
  align-self: flex-start;
  height: 34px;
  margin-top: var(--space-2);
  padding: 0 18px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  color: #fff;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out);
}

.claim-btn:hover:not(:disabled) {
  opacity: 0.9;
}

.claim-btn.claimed,
.claim-btn:disabled {
  background: var(--color-bg);
  color: var(--color-label-tertiary);
  cursor: not-allowed;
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

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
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

.w80 {
  width: 80%;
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
