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
    <section class="hero">
      <div class="hero-copy">
        <p class="eyebrow">优惠券中心</p>
        <h1>领券下单，立省一笔</h1>
        <p class="sub">满减券直接抵扣 · 折扣券按比例优惠</p>
      </div>
      <router-link to="/my-coupons" class="my-link">我的优惠券 →</router-link>
    </section>

    <div class="toolbar">
      <button
        v-for="tab in typeTabs"
        :key="tab.label"
        type="button"
        class="tab"
        :class="{ active: activeType === tab.value }"
        @click="changeType(tab.value)"
      >
        {{ tab.label }}
      </button>
      <span v-if="total" class="total-tip">共 {{ total }} 张可领</span>
    </div>

    <div v-if="loading" class="coupon-grid">
      <div v-for="n in 6" :key="n" class="coupon-card skeleton-card">
        <div class="sk sk-line w60" />
        <div class="sk sk-line w40" />
        <div class="sk sk-line w80" />
      </div>
    </div>

    <div v-else-if="filteredList.length" class="coupon-grid">
      <div v-for="coupon in filteredList" :key="coupon.id" class="coupon-card">
        <div class="card-left">
          <span class="coupon-value">{{ couponValue(coupon) }}</span>
          <span class="coupon-condition">{{ couponCondition(coupon) }}</span>
        </div>
        <div class="card-right">
          <span class="coupon-type" :class="isDiscount(coupon) ? 'discount' : 'reduce'">
            {{ isDiscount(coupon) ? '折扣券' : '满减券' }}
          </span>
          <span class="coupon-title">{{ coupon.title }}</span>
          <span class="coupon-expire">有效期至 {{ formatDate(coupon.validTo) }}</span>
          <span class="coupon-remain">
            剩余 {{ coupon.remain }} 张 / 共 {{ coupon.issued + coupon.remain }} 张
          </span>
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
      </div>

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

.hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 26px 30px;
  margin-bottom: 20px;
  border-radius: 16px;
  background: linear-gradient(120deg, #ff7a45, #e02e24 70%);
  color: #fff;
  box-shadow: 0 12px 26px rgba(224, 46, 36, 0.2);
}

.eyebrow {
  margin: 0;
  font-size: 12px;
  letter-spacing: 2px;
  opacity: 0.85;
}

.hero-copy h1 {
  margin: 10px 0 0;
  font-size: 26px;
}

.sub {
  margin: 10px 0 0;
  font-size: 13px;
  opacity: 0.9;
}

.my-link {
  flex-shrink: 0;
  padding: 9px 20px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.4);
  color: #fff;
  font-size: 13px;
  transition: all 0.2s;
}

.my-link:hover {
  background: rgba(255, 255, 255, 0.26);
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
}

.tab {
  padding: 8px 18px;
  border: none;
  border-radius: 999px;
  background: #fff;
  color: #666;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  box-shadow: 0 2px 8px rgba(17, 24, 39, 0.04);
}

.tab:hover {
  color: #e02e24;
}

.tab.active {
  background: #fff1f0;
  color: #e02e24;
  font-weight: 600;
}

.total-tip {
  margin-left: auto;
  font-size: 12px;
  color: #999;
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
  transition: all 0.2s;
}

.coupon-card:hover {
  border-color: #ffd9d2;
  box-shadow: 0 10px 24px rgba(224, 46, 36, 0.1);
}

.card-left {
  width: 132px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 20px 10px;
  background: linear-gradient(160deg, #fff4f1, #ffe6e0);
  border-right: 1px dashed #ffd0c9;
}

.coupon-value {
  font-size: 26px;
  font-weight: 700;
  color: #e02e24;
  line-height: 1.1;
}

.coupon-condition {
  font-size: 11px;
  color: #b86a5c;
  text-align: center;
}

.card-right {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
}

.coupon-type {
  align-self: flex-start;
  padding: 1px 8px;
  border-radius: 999px;
  font-size: 11px;
}

.coupon-type.reduce {
  background: #fff1f0;
  color: #e02e24;
}

.coupon-type.discount {
  background: #f4ecff;
  color: #7b3fe4;
}

.coupon-title {
  font-size: 14px;
  font-weight: 600;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.coupon-expire,
.coupon-remain {
  font-size: 12px;
  color: #a8abb2;
}

.claim-btn {
  align-self: flex-start;
  margin-top: 4px;
  height: 30px;
  padding: 0 18px;
  border: none;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s;
}

.claim-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 6px 14px rgba(224, 46, 36, 0.28);
}

.claim-btn.claimed,
.claim-btn:disabled {
  background: #f5f7fa;
  color: #a8abb2;
  cursor: not-allowed;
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

.w80 {
  width: 80%;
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
  .hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px;
  }

  .coupon-grid {
    grid-template-columns: 1fr;
  }

  .card-left {
    width: 108px;
  }
}
</style>
