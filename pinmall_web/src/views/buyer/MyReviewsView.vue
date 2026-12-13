<script setup>
import { reactive, ref } from 'vue'
import { getMyReviews } from '@/api/review'

const loading = ref(false)
const reviews = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 5
const rating = ref(null)
const brokenImages = reactive(new Set())

const ratingOptions = [
  { label: '全部', value: null },
  { label: '5 星', value: 5 },
  { label: '4 星', value: 4 },
  { label: '3 星', value: 3 },
  { label: '2 星', value: 2 },
  { label: '1 星', value: 1 }
]

async function fetchReviews() {
  loading.value = true
  try {
    const data = await getMyReviews({
      page: page.value,
      size: pageSize,
      rating: rating.value ?? undefined
    })
    reviews.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    reviews.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

fetchReviews()

function changeRating(value) {
  if (rating.value === value) return
  rating.value = value
  page.value = 1
  fetchReviews()
}

function handlePageChange(current) {
  page.value = current
  fetchReviews()
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function markBroken(id) {
  brokenImages.add(id)
}
</script>

<template>
  <div class="my-reviews-page">
    <header class="page-head">
      <div class="head-left">
        <h1>我的评价</h1>
        <p class="page-subtitle">{{ total ? `共 ${total} 条评价` : '你发表的商品评价' }}</p>
      </div>
    </header>

    <router-link to="/profile" class="back-link">
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
      个人中心
    </router-link>

    <div class="segmented" role="tablist" aria-label="评分筛选">
      <button
        v-for="option in ratingOptions"
        :key="String(option.value)"
        type="button"
        role="tab"
        class="segment"
        :aria-selected="rating === option.value"
        :class="{ active: rating === option.value }"
        @click="changeRating(option.value)"
      >
        {{ option.label }}
      </button>
    </div>

    <div v-if="loading" class="review-list">
      <div v-for="n in 3" :key="n" class="panel review-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-line w60" />
        <div class="sk sk-block" />
      </div>
    </div>

    <div v-else-if="reviews.length" class="review-list">
      <article
        v-for="(review, index) in reviews"
        :key="review.id"
        class="panel review-card"
        :style="{ animationDelay: `${index * 30}ms` }"
      >
        <router-link
          v-if="review.spuId"
          :to="`/spu/${review.spuId}`"
          class="product-row"
        >
          <div class="product-thumb">
            <img
              v-if="review.spuMainImage && !brokenImages.has(review.id)"
              :src="review.spuMainImage"
              :alt="review.spuTitle"
              @error="markBroken(review.id)"
            />
            <span v-else class="thumb-empty">暂无图片</span>
          </div>
          <div class="product-info">
            <span class="product-title">{{ review.spuTitle || '商品已下架' }}</span>
            <span class="product-specs">{{ review.specs || '默认规格' }}</span>
          </div>
          <span class="product-arrow" aria-hidden="true">›</span>
        </router-link>

        <div class="review-meta">
          <el-rate :model-value="review.rating" disabled />
          <span class="review-date">{{ formatDate(review.createdAt) }}</span>
        </div>

        <p class="review-content">{{ review.content || '用户未填写评价内容' }}</p>

        <div v-if="review.images && review.images.length" class="review-images">
          <el-image
            v-for="(url, index) in review.images"
            :key="`${review.id}-${index}`"
            class="review-image"
            :src="url"
            :preview-src-list="review.images"
            :initial-index="index"
            fit="cover"
            preview-teleported
          />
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
      <el-empty description="还没有发表过评价">
        <router-link to="/orders/unreviewed">
          <el-button type="danger" round>去评价已完成订单</el-button>
        </router-link>
      </el-empty>
    </div>
  </div>
</template>

<style scoped>
.my-reviews-page {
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

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 36px;
  margin-top: var(--space-2);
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

.segmented {
  display: flex;
  gap: 3px;
  margin-top: var(--space-2);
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

.review-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.review-card {
  padding: var(--space-4) var(--space-5);
  animation: rise var(--motion-base) var(--ease-out) backwards;
}

.product-row {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding-bottom: var(--space-3);
  border-bottom: 1px solid var(--color-separator);
}

.product-thumb {
  width: 56px;
  height: 56px;
  flex-shrink: 0;
  border-radius: 12px;
  overflow: hidden;
  background: var(--color-bg);
}

.product-thumb img {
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

.product-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.product-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-specs {
  align-self: flex-start;
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 12px;
}

.product-arrow {
  font-size: 20px;
  line-height: 1;
  color: var(--color-label-tertiary);
}

.review-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  margin-top: var(--space-3);
}

.review-meta :deep(.el-rate) {
  height: auto;
  --el-rate-fill-color: #ff9500;
}

.review-meta :deep(.el-rate__icon) {
  font-size: 16px;
  margin-right: 2px;
}

.review-date {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.review-content {
  margin: 10px 0 0;
  font-size: 14px;
  line-height: 1.6;
  color: var(--color-label);
  white-space: pre-wrap;
}

.review-images {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin-top: var(--space-3);
}

.review-image {
  width: 76px;
  height: 76px;
  border-radius: 10px;
  overflow: hidden;
  background: var(--color-bg);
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

.sk-block {
  height: 80px;
  border-radius: 12px;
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

  .review-card {
    padding: var(--space-3) var(--space-4);
  }
}
</style>
