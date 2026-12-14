<script setup>
import { onMounted, ref } from 'vue'
import { searchShops } from '@/api/shop'

const keywordInput = ref('')
const keyword = ref('')
const shops = ref([])
const total = ref(0)
const loading = ref(false)
const page = ref(1)
const pageSize = 12
const brokenLogos = ref(new Set())

async function fetchShops() {
  loading.value = true
  try {
    const data = await searchShops({
      keyword: keyword.value || undefined,
      page: page.value,
      size: pageSize
    })
    shops.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    shops.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  keyword.value = keywordInput.value.trim()
  page.value = 1
  fetchShops()
}

function clearSearch() {
  keywordInput.value = ''
  keyword.value = ''
  page.value = 1
  fetchShops()
}

function handlePageChange(current) {
  page.value = current
  fetchShops()
}

function markLogoBroken(id) {
  brokenLogos.value.add(id)
}

onMounted(fetchShops)
</script>

<template>
  <div class="shop-list-page">
    <header class="page-head">
      <h1>店铺搜索</h1>
      <p class="page-subtitle">
        <span v-if="keyword">“{{ keyword }}” 的相关店铺</span>
        <span v-else>搜索店铺，进入店铺选购商品</span>
      </p>
    </header>

    <div class="search-field">
      <svg class="search-icon" viewBox="0 0 24 24" aria-hidden="true">
        <circle cx="11" cy="11" r="7" />
        <path d="m20 20-3.5-3.5" />
      </svg>
      <input
        v-model="keywordInput"
        type="search"
        placeholder="搜索店铺名称"
        aria-label="搜索店铺名称"
        @keyup.enter="handleSearch"
      />
      <button v-if="keywordInput" type="button" class="search-action" @click="handleSearch">
        搜索
      </button>
    </div>

    <div v-if="keyword" class="search-summary">
      <span>共找到 {{ total }} 家店铺</span>
      <button type="button" class="summary-clear" @click="clearSearch">查看全部店铺</button>
    </div>

    <div v-if="loading && !shops.length" class="shop-grid">
      <div v-for="n in 6" :key="n" class="shop-card skeleton-card">
        <div class="sk shop-logo-sk" />
        <div class="sk-line-group">
          <div class="sk sk-line w50" />
          <div class="sk sk-line w30" />
        </div>
      </div>
    </div>

    <div v-else-if="shops.length" class="shop-grid">
      <router-link
        v-for="(shop, index) in shops"
        :key="shop.id"
        :to="`/shops/${shop.id}`"
        class="shop-card"
        :style="{ animationDelay: `${index * 30}ms` }"
      >
        <span class="shop-logo">
          <img
            v-if="shop.logo && !brokenLogos.has(shop.id)"
            :src="shop.logo"
            :alt="shop.shopName"
            @error="markLogoBroken(shop.id)"
          />
          <span v-else>{{ (shop.shopName || '店').slice(0, 1) }}</span>
        </span>
        <span class="shop-info">
          <span class="shop-name">{{ shop.shopName }}</span>
          <span class="shop-count">在售商品 {{ shop.productCount ?? 0 }} 件</span>
        </span>
        <span class="shop-enter">进店逛逛 ›</span>
      </router-link>
    </div>

    <div v-else-if="!loading" class="panel empty-wrap">
      <el-empty :description="keyword ? '没有找到相关店铺' : '暂无店铺'" />
    </div>

    <div v-if="total > pageSize" class="pager">
      <el-pagination
        background
        layout="prev, pager, next"
        :total="total"
        :current-page="page"
        :page-size="pageSize"
        @current-change="handlePageChange"
      />
    </div>
  </div>
</template>

<style scoped>
.shop-list-page {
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

/* iOS 搜索框 */
.search-field {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  height: 40px;
  margin-top: 20px;
  padding: 0 var(--space-3);
  border-radius: 12px;
  background: #e3e3e8;
  transition: background-color var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) var(--ease-out);
}

.search-field:focus-within {
  background: var(--color-surface);
  box-shadow: 0 0 0 3px rgba(255, 59, 48, 0.12);
}

.search-icon {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  fill: none;
  stroke: var(--color-label-secondary);
  stroke-width: 2;
  stroke-linecap: round;
}

.search-field input {
  flex: 1;
  min-width: 0;
  height: 100%;
  border: none;
  outline: none;
  background: transparent;
  font-family: inherit;
  font-size: 16px;
  color: var(--color-label);
  appearance: none;
}

.search-field input::placeholder {
  color: var(--color-label-tertiary);
}

.search-field input::-webkit-search-cancel-button {
  display: none;
}

.search-action {
  flex-shrink: 0;
  padding: 0 2px;
  border: none;
  background: none;
  color: var(--color-brand);
  font-family: inherit;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
}

.search-summary {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  margin-top: var(--space-3);
  font-size: 13px;
  color: var(--color-label-secondary);
}

.summary-clear {
  padding: 0;
  border: none;
  background: none;
  color: var(--color-brand);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
}

.shop-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.shop-card {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-4);
  border-radius: var(--radius-card);
  background: var(--color-surface);
  text-decoration: none;
  animation: rise var(--motion-base) var(--ease-out) backwards;
  transition: transform var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) var(--ease-out);
}

.shop-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.08);
}

.shop-logo {
  width: 56px;
  height: 56px;
  flex-shrink: 0;
  border-radius: 14px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-size: 22px;
  font-weight: 700;
}

.shop-logo img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.shop-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.shop-name {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.shop-count {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.shop-enter {
  flex-shrink: 0;
  font-size: 13px;
  color: var(--color-brand);
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.empty-wrap {
  margin-top: var(--space-4);
  padding: var(--space-6) 0;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: var(--space-5);
}

.pager :deep(.el-pagination) {
  --el-pagination-button-bg-color: transparent;
  --el-pagination-hover-color: var(--color-brand);
  flex-wrap: wrap;
  justify-content: center;
}

.pager :deep(.el-pager li),
.pager :deep(.btn-prev),
.pager :deep(.btn-next) {
  border-radius: 8px;
  background: var(--color-surface);
}

.pager :deep(.el-pager li.is-active) {
  background: var(--color-brand);
  color: #fff;
}

/* 骨架屏 */
.skeleton-card {
  animation: none;
}

.shop-logo-sk {
  width: 56px;
  height: 56px;
  border-radius: 14px;
}

.sk-line-group {
  flex: 1;
}

.sk {
  background: linear-gradient(90deg, var(--color-bg) 25%, #e9ebef 37%, var(--color-bg) 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 14px;
  border-radius: 7px;
  margin-bottom: 12px;
}

.w30 {
  width: 30%;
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

@media (max-width: 768px) {
  .page-head h1 {
    font-size: 28px;
  }

  .shop-grid {
    grid-template-columns: 1fr;
  }

  .shop-enter {
    display: none;
  }
}
</style>
