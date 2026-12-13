<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminReviews, deleteAdminReview } from '@/api/admin/review'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({ rating: null, keyword: '' })
const brokenImages = ref(new Set())

const ratingTabs = [
  { label: '全部', value: null },
  { label: '5 星', value: 5 },
  { label: '4 星', value: 4 },
  { label: '3 星', value: 3 },
  { label: '2 星', value: 2 },
  { label: '1 星', value: 1 }
]

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function avatarText(row) {
  return (row.nickname || '买').slice(0, 1)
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

async function fetchList() {
  loading.value = true
  try {
    const data = await getAdminReviews({
      rating: query.rating ?? undefined,
      keyword: query.keyword.trim() || undefined,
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
  if (query.rating === value) return
  query.rating = value
  page.value = 1
  fetchList()
}

function handleSearch() {
  page.value = 1
  fetchList()
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除这条评价吗？删除后不可恢复。', '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteAdminReview(row.id)
    ElMessage.success('评价已删除')
    list.value = list.value.filter((item) => item.id !== row.id)
    total.value = Math.max(total.value - 1, 0)
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="admin-reviews">
    <div class="page-head">
      <div class="head-left">
        <h1>评价监管</h1>
        <span v-if="total" class="head-count">共 {{ total }} 条评价</span>
      </div>
    </div>

    <div class="toolbar panel">
      <el-input
        v-model="query.keyword"
        class="search-input"
        placeholder="搜索评价内容"
        clearable
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-button type="primary" @click="handleSearch">搜索</el-button>
      <div class="tabs">
        <button
          v-for="tab in ratingTabs"
          :key="tab.label"
          type="button"
          class="tab"
          :class="{ active: query.rating === tab.value }"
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
          <el-button link type="danger" @click="handleDelete(review)">删除</el-button>
        </div>
        <div v-if="review.spuTitle || review.specs" class="review-product">
          <span class="product-title">{{ review.spuTitle || '未知商品' }}</span>
          <span v-if="review.specs" class="product-specs">{{ review.specs }}</span>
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

      <div class="pager">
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
.admin-reviews {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 14px;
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

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 14px 18px;
  margin-bottom: 16px;
}

.search-input {
  width: 220px;
}

.tabs {
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
}

.tab {
  padding: 7px 14px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: #666;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.tab:hover {
  color: var(--color-info);
  background: var(--color-info-tint);
}

.tab.active {
  color: var(--color-info);
  background: var(--color-info-tint);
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
  background: linear-gradient(135deg, #7fb1ff, var(--color-info));
  color: #fff;
  font-size: 15px;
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

.review-product {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  font-size: 13px;
  color: #5b6472;
}

.review-product .product-title {
  font-weight: 500;
}

.review-product .product-specs {
  color: #8a93a3;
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
  width: 72px;
  height: 72px;
  border-radius: 8px;
  overflow: hidden;
  background: #f7f8fa;
  border: 1px solid var(--color-separator);
}

.review-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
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
  margin-top: 4px;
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
</style>
