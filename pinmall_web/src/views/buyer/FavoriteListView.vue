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
    <header class="page-head">
      <h1>我的收藏</h1>
      <p class="page-subtitle">{{ total ? `共 ${total} 件商品` : '收藏喜欢的商品' }}</p>
    </header>

    <router-link to="/products" class="continue-link">继续逛逛</router-link>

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
      <div v-for="(item, index) in list" :key="item.id" class="product-card" :style="{ animationDelay: `${index * 30}ms` }">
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
            <div class="meta">已售 {{ item.sales ?? 0 }}</div>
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

.continue-link {
  display: inline-flex;
  align-items: center;
  height: 36px;
  margin-top: var(--space-2);
  color: var(--color-brand);
  font-size: 15px;
}

.product-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.product-card {
  display: flex;
  flex-direction: column;
  border-radius: var(--radius-card);
  overflow: hidden;
  background: var(--color-surface);
  animation: rise var(--motion-base) var(--ease-out) backwards;
  transition: transform var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) var(--ease-out);
}

.product-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.08);
}

.card-link {
  display: flex;
  flex-direction: column;
  flex: 1;
}

.thumb {
  position: relative;
  aspect-ratio: 1 / 1;
  background: var(--color-bg);
  overflow: hidden;
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform var(--motion-base) var(--ease-out);
}

.product-card:hover .thumb img {
  transform: scale(1.03);
}

.thumb-empty {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--color-label-tertiary);
  font-size: 12px;
  background: #f7f7fa;
}

.off-tag {
  position: absolute;
  top: 8px;
  left: 8px;
  padding: 3px 8px;
  border-radius: 8px;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  font-size: 11px;
}

.card-body {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 12px;
}

.title {
  font-size: 13px;
  line-height: 1.45;
  color: var(--color-label);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 38px;
}

.price-row {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.price {
  font-size: 18px;
  font-weight: 700;
  color: var(--color-brand);
  letter-spacing: -0.2px;
}

.price i {
  font-style: normal;
  font-size: 12px;
  margin-right: 1px;
}

.meta {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.remove-btn {
  height: 36px;
  margin: 0 12px 12px;
  border: none;
  border-radius: 10px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out);
}

.remove-btn:hover {
  background: var(--color-brand-tint);
  color: var(--color-brand);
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
  padding: 0;
  animation: none;
}

.skeleton-card .thumb.sk {
  aspect-ratio: 1 / 1;
  border-radius: 0;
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

.w90 {
  width: 90%;
}

.w50 {
  width: 50%;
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

@media (max-width: 1024px) {
  .product-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .page-head h1 {
    font-size: 28px;
  }

  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
