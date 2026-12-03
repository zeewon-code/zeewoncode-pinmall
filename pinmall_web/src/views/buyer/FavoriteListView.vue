<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getFavorites, removeFavorite } from '@/api/favorite'

const router = useRouter()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(12)
const brokenImages = ref(new Set())

function priceText(item) {
  if (item.minPrice == null || Number(item.minPrice) === 0) return '暂无报价'
  if (item.maxPrice != null && Number(item.maxPrice) > Number(item.minPrice)) {
    return `${item.minPrice} ~ ${item.maxPrice}`
  }
  return `${item.minPrice}`
}

function markBroken(id) {
  brokenImages.value.add(id)
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getFavorites({ page: page.value, size: size.value })
    list.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

async function handleRemove(item) {
  try {
    await ElMessageBox.confirm(`确定取消收藏「${item.title}」吗？`, '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await removeFavorite(item.id)
    ElMessage.success('已取消收藏')
    list.value = list.value.filter((row) => row.id !== item.id)
    total.value = Math.max(total.value - 1, 0)
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

fetchList()
</script>

<template>
  <div class="favorite-page">
    <div class="page-head">
      <div class="head-left">
        <h1>我的收藏</h1>
        <span v-if="total" class="head-count">共 {{ total }} 件</span>
      </div>
      <router-link to="/products" class="more-link">继续逛逛 →</router-link>
    </div>

    <div v-if="loading" class="product-grid">
      <div v-for="n in 4" :key="n" class="product-card skeleton-card">
        <div class="thumb sk" />
        <div class="card-body">
          <div class="sk sk-line w90" />
          <div class="sk sk-line w50" />
        </div>
      </div>
    </div>

    <div v-else-if="list.length" class="product-grid">
      <div v-for="item in list" :key="item.id" class="product-card">
        <router-link :to="`/spu/${item.id}`" class="card-link">
          <div class="thumb">
            <img
              v-if="item.mainImage && !brokenImages.has(item.id)"
              :src="item.mainImage"
              :alt="item.title"
              loading="lazy"
              @error="markBroken(item.id)"
            />
            <div v-else class="thumb-empty">暂无图片</div>
            <span v-if="item.status === 0" class="off-tag">已下架</span>
          </div>
          <div class="card-body">
            <div class="title" :title="item.title">{{ item.title }}</div>
            <div class="price-row">
              <span class="price">
                <i v-if="item.minPrice != null && Number(item.minPrice) > 0">¥</i>{{ priceText(item) }}
              </span>
            </div>
            <div class="meta">
              <span>已售 {{ item.sales ?? 0 }}</span>
            </div>
          </div>
        </router-link>
        <button type="button" class="remove-btn" @click="handleRemove(item)">
          取消收藏
        </button>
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
      <el-empty description="还没有收藏的商品">
        <el-button type="danger" round @click="router.push('/products')">去逛逛</el-button>
      </el-empty>
    </div>
  </div>
</template>

<style scoped>
.favorite-page {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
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

.product-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.product-card {
  position: relative;
  display: flex;
  flex-direction: column;
  border-radius: 14px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
  transition: all 0.2s;
}

.product-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 12px 26px rgba(17, 24, 39, 0.1);
  border-color: #ffd9d2;
}

.card-link {
  display: flex;
  flex-direction: column;
  flex: 1;
}

.thumb {
  position: relative;
  aspect-ratio: 1 / 1;
  background: #f7f8fa;
  overflow: hidden;
}

.thumb img {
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
  font-size: 12px;
  background: linear-gradient(135deg, #fafbfc, #f2f3f5);
}

.off-tag {
  position: absolute;
  top: 10px;
  left: 10px;
  padding: 2px 9px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  font-size: 11px;
}

.card-body {
  padding: 12px 14px 8px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex: 1;
}

.title {
  font-size: 13px;
  color: #333;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 39px;
}

.price-row {
  display: flex;
  align-items: baseline;
}

.price {
  font-size: 18px;
  font-weight: 700;
  color: #e02e24;
}

.price i {
  font-style: normal;
  font-size: 12px;
  margin-right: 1px;
}

.meta {
  font-size: 12px;
  color: #a8abb2;
}

.remove-btn {
  margin: 0 14px 12px;
  height: 30px;
  border-radius: 999px;
  border: 1px solid #e8e8e8;
  background: #fff;
  color: #666;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
}

.remove-btn:hover {
  border-color: #ffb3ab;
  color: #e02e24;
  background: #fff5f3;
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
  padding: 0;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.product-card.skeleton-card .thumb.sk {
  aspect-ratio: 1 / 1;
}

.sk-line {
  height: 13px;
  border-radius: 7px;
  margin-bottom: 12px;
}

.w90 {
  width: 90%;
}

.w50 {
  width: 50%;
}

@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

@media (max-width: 1024px) {
  .product-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
