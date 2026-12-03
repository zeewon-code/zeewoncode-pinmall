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
    <div class="page-head">
      <div class="head-left">
        <h1>我的优惠券</h1>
        <span v-if="total" class="head-count">共 {{ total }} 张</span>
      </div>
      <router-link to="/coupons" class="more-link">去领券中心 →</router-link>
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

    <div v-if="loading" class="coupon-grid">
      <div v-for="n in 4" :key="n" class="coupon-card skeleton-card">
        <div class="sk sk-line w60" />
        <div class="sk sk-line w40" />
      </div>
    </div>

    <div v-else-if="list.length" class="coupon-grid">
      <div
        v-for="coupon in list"
        :key="coupon.id"
        class="coupon-card"
        :class="{ disabled: coupon.status !== 0 }"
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
            去使用 →
          </router-link>
        </div>
      </div>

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

.more-link {
  font-size: 13px;
  color: #e02e24;
}

.more-link:hover {
  text-decoration: underline;
}

.status-tabs {
  display: flex;
  gap: 4px;
  padding: 8px 12px;
  margin-bottom: 16px;
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.status-tab {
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

.coupon-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.coupon-card {
  display: flex;
  overflow: hidden;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.coupon-card.disabled {
  opacity: 0.72;
}

.card-left {
  width: 122px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 18px 8px;
  background: linear-gradient(160deg, #fff4f1, #ffe6e0);
  border-right: 1px dashed #ffd0c9;
}

.coupon-card.disabled .card-left {
  background: linear-gradient(160deg, #f7f8fa, #eef0f3);
  border-right-color: #e4e7ed;
}

.coupon-value {
  font-size: 24px;
  font-weight: 700;
  color: #e02e24;
  line-height: 1.1;
}

.coupon-card.disabled .coupon-value {
  color: #a8abb2;
}

.coupon-condition {
  font-size: 11px;
  color: #b86a5c;
  text-align: center;
}

.coupon-card.disabled .coupon-condition {
  color: #a8abb2;
}

.card-right {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 15px 18px;
}

.card-top {
  display: flex;
  align-items: center;
  gap: 10px;
}

.coupon-title {
  flex: 1;
  min-width: 0;
  font-size: 14px;
  font-weight: 600;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.status-tag {
  flex-shrink: 0;
  padding: 1px 8px;
  border-radius: 999px;
  font-size: 11px;
}

.status-0 {
  background: #edf9f1;
  color: #1f9d63;
}

.status-1 {
  background: #f5f7fa;
  color: #909399;
}

.status-2 {
  background: #fff7e6;
  color: #d48806;
}

.coupon-type {
  font-size: 12px;
  color: #909399;
}

.coupon-expire {
  font-size: 12px;
  color: #a8abb2;
}

.use-link {
  align-self: flex-start;
  margin-top: 2px;
  font-size: 12px;
  color: #e02e24;
}

.use-link:hover {
  text-decoration: underline;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.empty-panel {
  padding: 48px 0;
}

.pager {
  grid-column: 1 / -1;
  display: flex;
  justify-content: center;
  margin-top: 8px;
}

.skeleton-card {
  flex-direction: column;
  padding: 20px;
  gap: 12px;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 13px;
  border-radius: 7px;
  width: 100%;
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
  .coupon-grid {
    grid-template-columns: 1fr;
  }
}
</style>
