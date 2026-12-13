<script setup>
import { computed, onMounted, ref } from 'vue'
import { getMerchantReviews, getMerchantReviewStat } from '@/api/merchant/review'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const rating = ref(null)
const stat = ref(null)
const brokenImages = ref(new Set())

const ratingTabs = [
  { label: '全部', value: null },
  { label: '5 星', value: 5 },
  { label: '4 星', value: 4 },
  { label: '3 星', value: 3 },
  { label: '2 星', value: 2 },
  { label: '1 星', value: 1 }
]

const avgRating = computed(() => {
  const value = Number(stat.value?.avgRating)
  return Number.isFinite(value) ? value.toFixed(1) : '-'
})

const distRows = computed(() => {
  const dist = stat.value?.ratingDist || {}
  const count = Number(stat.value?.total || 0)
  return [5, 4, 3, 2, 1].map((star) => {
    const value = Number(dist[String(star)] ?? dist[star] ?? 0)
    return {
      star,
      count: value,
      percent: count > 0 ? Math.round((value / count) * 100) : 0
    }
  })
})

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function avatarText(review) {
  return (review.nickname || '买').slice(0, 1)
}

function reviewImages(review) {
  if (!review.images) return []
  if (Array.isArray(review.images)) return review.images
  try {
    const parsed = JSON.parse(review.images)
    return Array.isArray(parsed) ? parsed : []
  } catch (e) {
    return []
  }
}

function markBroken(key) {
  brokenImages.value.add(key)
}

async function fetchStat() {
  try {
    stat.value = await getMerchantReviewStat()
  } catch (e) {
    stat.value = null
  }
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getMerchantReviews({
      rating: rating.value ?? undefined,
      page: page.value,
      size: size.value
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

function changeRating(value) {
  if (rating.value === value) return
  rating.value = value
  page.value = 1
  fetchList()
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

onMounted(() => {
  fetchStat()
  fetchList()
})
</script>

<template>
  <div class="merchant-reviews">
    <div class="page-head">
      <div class="head-left">
        <h1>评价管理</h1>
        <span v-if="total" class="head-count">共 {{ total }} 条评价</span>
      </div>
    </div>

    <div class="panel stat-panel">
      <div class="stat-score">
        <span class="score-value">{{ avgRating }}</span>
        <span class="score-label">综合评分</span>
        <el-rate
          :model-value="Number(stat?.avgRating) || 0"
          disabled
          allow-half
          class="score-rate"
        />
      </div>
      <div class="stat-dist">
        <div v-for="row in distRows" :key="row.star" class="dist-row">
          <span class="dist-star">{{ row.star }} 星</span>
          <div class="dist-bar">
            <div class="dist-fill" :style="{ width: `${row.percent}%` }" />
          </div>
          <span class="dist-count">{{ row.count }} 条</span>
        </div>
      </div>
    </div>

    <div class="toolbar panel">
      <div class="tabs">
        <button
          v-for="tab in ratingTabs"
          :key="tab.label"
          type="button"
          class="tab"
          :class="{ active: rating === tab.value }"
          @click="changeRating(tab.value)"
        >
          {{ tab.label }}
        </button>
      </div>
    </div>

    <div v-if="loading" class="review-list">
      <div v-for="n in 3" :key="n" class="panel review-card skeleton-card">
        <div class="sk sk-line w30" />
        <div class="sk sk-line w90" />
        <div class="sk sk-line w60" />
      </div>
    </div>

    <div v-else-if="list.length" class="review-list">
      <div v-for="review in list" :key="review.id" class="panel review-card">
        <div class="review-head">
          <span class="avatar">{{ avatarText(review) }}</span>
          <div class="review-meta">
            <span class="nickname">{{ review.nickname || '匿名买家' }}</span>
            <el-rate :model-value="review.rating || 0" disabled size="small" />
          </div>
          <span class="review-time">{{ formatDate(review.createdAt) }}</span>
        </div>
        <p v-if="review.content" class="review-content">{{ review.content }}</p>
        <div v-if="reviewImages(review).length" class="review-images">
          <div
            v-for="(img, index) in reviewImages(review)"
            :key="`${review.id}-${index}`"
            class="review-img"
          >
            <img
              v-if="!brokenImages.has(`${review.id}-${index}`)"
              :src="img"
              alt="评价图片"
              @error="markBroken(`${review.id}-${index}`)"
            />
            <span v-else class="img-empty">失效</span>
          </div>
        </div>
      </div>

      <div v-if="total > 0" class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="size"
          :current-page="page"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <div v-else class="panel empty-panel">
      <el-empty description="暂无评价" :image-size="80" />
    </div>
  </div>
</template>

<style scoped>
.merchant-reviews {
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

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.stat-panel {
  display: flex;
  gap: 40px;
  padding: 22px 26px;
  margin-bottom: 16px;
}

.stat-score {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding-right: 40px;
  border-right: 1px dashed var(--color-separator);
}

.score-value {
  font-size: 40px;
  font-weight: 700;
  color: var(--color-brand);
  line-height: 1.1;
}

.score-label {
  margin-top: 6px;
  font-size: 12px;
  color: #999;
}

.score-rate {
  margin-top: 6px;
}

.stat-dist {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.dist-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.dist-star {
  width: 34px;
  flex-shrink: 0;
  font-size: 12px;
  color: #666;
}

.dist-bar {
  flex: 1;
  height: 8px;
  border-radius: 999px;
  background: var(--color-bg);
  overflow: hidden;
}

.dist-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #ffb347, var(--color-brand));
  transition: width 0.3s;
}

.dist-count {
  width: 44px;
  flex-shrink: 0;
  text-align: right;
  font-size: 12px;
  color: var(--color-label-secondary);
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
  margin-bottom: 16px;
}

.tabs {
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
}

.tab {
  padding: 7px 16px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: #666;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.tab:hover {
  color: var(--color-brand);
  background: var(--color-brand-tint);
}

.tab.active {
  color: var(--color-brand);
  background: var(--color-brand-tint);
  font-weight: 600;
}

.review-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.review-card {
  padding: 16px 20px;
}

.review-head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.avatar {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  border-radius: 50%;
  background: linear-gradient(135deg, #ffb199, var(--color-brand));
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.review-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.nickname {
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.review-time {
  flex-shrink: 0;
  font-size: 12px;
  color: var(--color-label-secondary);
}

.review-content {
  margin: 10px 0 0;
  font-size: 14px;
  line-height: 1.7;
  color: #555;
  word-break: break-all;
}

.review-images {
  display: flex;
  gap: 8px;
  margin-top: 10px;
  flex-wrap: wrap;
}

.review-img {
  width: 74px;
  height: 74px;
  border-radius: 8px;
  overflow: hidden;
  background: #f7f8fa;
  border: 1px solid var(--color-separator);
}

.review-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.img-empty {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--color-label-tertiary);
  font-size: 11px;
}

.pager {
  margin-top: 8px;
  display: flex;
  justify-content: flex-end;
}

.empty-panel {
  padding: 40px 0;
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
  height: 13px;
  border-radius: 7px;
  margin-bottom: 12px;
}

.w30 {
  width: 30%;
}

.w60 {
  width: 60%;
}

.w90 {
  width: 90%;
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
  .stat-panel {
    flex-direction: column;
    gap: 18px;
  }

  .stat-score {
    padding-right: 0;
    padding-bottom: 16px;
    border-right: none;
    border-bottom: 1px dashed var(--color-separator);
  }
}
</style>
