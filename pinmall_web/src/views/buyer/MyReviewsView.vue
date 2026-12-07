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
    <div class="page-head">
      <div class="head-left">
        <h1>我的评价</h1>
        <span v-if="total" class="head-count">共 {{ total }} 条</span>
      </div>
      <router-link to="/profile" class="back-link">← 返回个人中心</router-link>
    </div>

    <div class="panel filter-bar">
      <span class="filter-label">评分筛选</span>
      <div class="filter-options">
        <button
          v-for="option in ratingOptions"
          :key="String(option.value)"
          type="button"
          class="filter-btn"
          :class="{ active: rating === option.value }"
          @click="changeRating(option.value)"
        >
          {{ option.label }}
        </button>
      </div>
    </div>

    <div v-if="loading" class="review-list">
      <div v-for="n in 3" :key="n" class="panel review-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-line w60" />
        <div class="sk sk-block" />
      </div>
    </div>

    <div v-else-if="reviews.length" class="review-list">
      <div v-for="review in reviews" :key="review.id" class="panel review-card">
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
          <span class="product-arrow">›</span>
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
  max-width: 820px;
  margin: 0 auto;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.page-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.head-left {
  display: flex;
  align-items: baseline;
  gap: 10px;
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

.back-link {
  font-size: 13px;
  color: #e02e24;
}

.filter-bar {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 18px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}

.filter-label {
  font-size: 13px;
  color: #999;
}

.filter-options {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-btn {
  height: 28px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid #ececec;
  background: #fafafa;
  color: #666;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
}

.filter-btn:hover {
  border-color: #ffd0c9;
  color: #e02e24;
}

.filter-btn.active {
  border-color: #e02e24;
  background: #fff1f0;
  color: #e02e24;
  font-weight: 600;
}

.review-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.review-card {
  padding: 18px 20px;
}

.product-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px dashed #f0f0f0;
}

.product-thumb {
  width: 58px;
  height: 58px;
  flex-shrink: 0;
  border-radius: 10px;
  overflow: hidden;
  border: 1px solid #f2f2f2;
  background: #f7f8fa;
}

.product-thumb img {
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
  color: #c0c4cc;
  font-size: 11px;
  background: linear-gradient(135deg, #fafbfc, #f2f3f5);
}

.product-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.product-title {
  font-size: 14px;
  font-weight: 600;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-specs {
  font-size: 12px;
  color: #999;
}

.product-arrow {
  flex-shrink: 0;
  font-size: 20px;
  color: #c0c4cc;
}

.review-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
}

.review-date {
  font-size: 12px;
  color: #a8abb2;
}

.review-content {
  margin: 10px 0 0;
  font-size: 14px;
  line-height: 1.7;
  color: #555;
  word-break: break-word;
}

.review-images {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 12px;
}

.review-image {
  width: 84px;
  height: 84px;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid #f2f2f2;
  cursor: zoom-in;
}

.pager {
  display: flex;
  justify-content: center;
  padding: 8px 0 4px;
}

.empty-panel {
  padding: 48px 20px;
}

.skeleton-card {
  padding: 20px;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
  border-radius: 8px;
}

.sk-line {
  height: 14px;
  margin-bottom: 14px;
}

.sk-block {
  height: 36px;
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
  .review-card {
    padding: 14px;
  }

  .review-image {
    width: 72px;
    height: 72px;
  }
}
</style>
