<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getCategories, getSpuList } from '@/api/spu'
import { useUserStore } from '@/stores/user'
import { useNotificationStore } from '@/stores/notification'
import {
  getSearchHistory,
  addSearchHistory,
  clearSearchHistory
} from '@/utils/searchHistory'

const router = useRouter()
const userStore = useUserStore()
const notificationStore = useNotificationStore()

const categories = ref([])
const products = ref([])
const categoryLoading = ref(true)
const productLoading = ref(true)
const keyword = ref('')
const brokenImages = ref(new Set())
const history = ref(getSearchHistory())

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '早上好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const welcomeName = computed(() => userStore.nickname || '朋友')

const quickLinks = computed(() => [
  {
    title: '我的订单',
    desc: '全部订单',
    to: '/orders',
    tint: '#007aff',
    icon: 'M8 6h12M8 12h12M8 18h12M4.5 6h.01M4.5 12h.01M4.5 18h.01'
  },
  {
    title: '购物车',
    desc: '待结算商品',
    to: '/cart',
    tint: '#ff9500',
    icon: 'M3 4h2l2.4 11.2a2 2 0 0 0 2 1.6h7.7a2 2 0 0 0 2-1.6L21 8H6M9 20a1 1 0 1 0 0-2 1 1 0 0 0 0 2Zm9 0a1 1 0 1 0 0-2 1 1 0 0 0 0 2Z'
  },
  {
    title: '退款 / 售后',
    desc: '退款进度',
    to: '/orders/refunds',
    tint: '#34c759',
    icon: 'M9 14 4 9l5-5M4 9h9a6 6 0 0 1 0 12H7'
  },
  {
    title: '消息中心',
    desc: '通知消息',
    to: '/messages',
    tint: '#ff3b30',
    icon: 'M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9M13.7 21a2 2 0 0 1-3.4 0',
    badge: notificationStore.unreadCount
  }
])

async function loadCategories() {
  categoryLoading.value = true
  try {
    categories.value = (await getCategories()) || []
  } catch (e) {
    categories.value = []
  } finally {
    categoryLoading.value = false
  }
}

async function loadProducts() {
  productLoading.value = true
  try {
    const data = await getSpuList({ sort: 'sales', page: 1, pageSize: 8 })
    products.value = data?.records || []
  } catch (e) {
    products.value = []
  } finally {
    productLoading.value = false
  }
}

loadCategories()
loadProducts()
notificationStore.fetchUnreadCount()

function handleSearch() {
  const value = keyword.value.trim()
  if (value) {
    addSearchHistory(value)
    history.value = getSearchHistory()
  }
  router.push({ path: '/products', query: value ? { keyword: value } : {} })
}

function handleHistoryClick(item) {
  keyword.value = item
  handleSearch()
}

function handleClearHistory() {
  clearSearchHistory()
  history.value = []
}

function goCategory(categoryId) {
  router.push({ path: '/products', query: { categoryId } })
}

function markImageBroken(id) {
  brokenImages.value.add(id)
}

function priceText(item) {
  if (item.minPrice == null) return '暂无报价'
  if (item.maxPrice != null && Number(item.maxPrice) > Number(item.minPrice)) {
    return `${item.minPrice} ~ ${item.maxPrice}`
  }
  return `${item.minPrice}`
}
</script>

<template>
  <div class="home-page">
    <header class="page-title">
      <h1>{{ greeting }}，{{ welcomeName }}</h1>
      <p class="page-subtitle">拼着买更便宜 · 精选好物 · 极速发货</p>
    </header>

    <div class="search-field">
      <svg class="search-icon" viewBox="0 0 24 24" aria-hidden="true">
        <circle cx="11" cy="11" r="7" />
        <path d="m20 20-3.5-3.5" />
      </svg>
      <input
        v-model="keyword"
        type="search"
        placeholder="搜索你想买的商品"
        aria-label="搜索商品"
        @keyup.enter="handleSearch"
      />
      <button v-if="keyword" type="button" class="search-action" @click="handleSearch">
        搜索
      </button>
    </div>

    <div v-if="history.length" class="history">
      <span class="history-label">最近搜索</span>
      <button
        v-for="item in history"
        :key="item"
        type="button"
        class="history-chip"
        @click="handleHistoryClick(item)"
      >
        {{ item }}
      </button>
      <button type="button" class="history-clear" @click="handleClearHistory">清空</button>
    </div>

    <section class="quick-grid">
      <router-link
        v-for="(link, index) in quickLinks"
        :key="link.to"
        :to="link.to"
        class="quick-card"
        :style="{ animationDelay: `${index * 40}ms` }"
      >
        <span
          class="quick-icon"
          :style="{ color: link.tint, backgroundColor: `${link.tint}1a` }"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path :d="link.icon" />
          </svg>
        </span>
        <span class="quick-body">
          <span class="quick-title">
            {{ link.title }}
            <span v-if="link.badge" class="quick-badge">
              {{ link.badge > 99 ? '99+' : link.badge }}
            </span>
          </span>
          <span class="quick-desc">{{ link.desc }}</span>
        </span>
      </router-link>
    </section>

    <section class="section">
      <div class="section-head">
        <h2>分类专区</h2>
        <router-link to="/products" class="section-more">全部</router-link>
      </div>

      <div v-if="categoryLoading" class="cat-list">
        <div v-for="n in 4" :key="n" class="cat-card skeleton-card">
          <div class="sk sk-line w40" />
          <div class="sk sk-line w70" />
        </div>
      </div>

      <div v-else-if="categories.length" class="cat-list">
        <div v-for="cat in categories" :key="cat.id" class="cat-card">
          <div class="cat-title">{{ cat.name }}</div>
          <div class="cat-children">
            <button
              v-for="child in cat.children || []"
              :key="child.id"
              type="button"
              class="cat-chip"
              @click="goCategory(child.id)"
            >
              {{ child.name }}
            </button>
          </div>
        </div>
      </div>

      <div v-else class="empty-block">暂无分类</div>
    </section>

    <section class="section">
      <div class="section-head">
        <h2>猜你喜欢</h2>
        <router-link to="/products" class="section-more">更多</router-link>
      </div>

      <div v-if="productLoading" class="product-grid">
        <div v-for="n in 4" :key="n" class="product-card skeleton-card">
          <div class="thumb sk" />
          <div class="card-body">
            <div class="sk sk-line w90" />
            <div class="sk sk-line w60" />
            <div class="sk sk-line w40" />
          </div>
        </div>
      </div>

      <div v-else-if="products.length" class="product-grid">
        <router-link
          v-for="(item, index) in products"
          :key="item.id"
          :to="`/spu/${item.id}`"
          class="product-card"
          :style="{ animationDelay: `${index * 30}ms` }"
        >
          <div class="thumb">
            <img
              v-if="item.mainImage && !brokenImages.has(item.id)"
              :src="item.mainImage"
              :alt="item.title"
              loading="lazy"
              @error="markImageBroken(item.id)"
            />
            <div v-else class="thumb-empty">暂无图片</div>
            <span v-if="item.hasGroupon" class="badge">可拼团</span>
          </div>
          <div class="card-body">
            <div class="title" :title="item.title">{{ item.title }}</div>
            <div class="price-row">
              <span class="price">
                <i v-if="item.minPrice != null">¥</i>{{ priceText(item) }}
              </span>
              <span v-if="item.hasGroupon && item.groupPrice != null" class="group-chip">
                拼团 ¥{{ item.groupPrice }}
              </span>
            </div>
            <div class="meta">
              <span>已售 {{ item.sales ?? 0 }}</span>
              <span class="meta-tag">包邮</span>
            </div>
          </div>
        </router-link>
      </div>

      <div v-else class="empty-block">暂无商品</div>
    </section>
  </div>
</template>

<style scoped>
.home-page {
  width: 100%;
}

.page-title h1 {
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

/* 搜索：iOS 搜索框 */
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

.history {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
  margin-top: var(--space-3);
}

.history-label {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.history-chip {
  padding: 5px 12px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-surface);
  color: var(--color-label);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out);
}

.history-chip:hover {
  background: #e9e9ee;
}

.history-clear {
  padding: 0;
  border: none;
  background: none;
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
}

/* 快捷入口：白卡 + 语义色图标 */
.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-3);
  margin-top: var(--space-5);
}

.quick-card {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  min-height: 72px;
  padding: 14px;
  border-radius: var(--radius-card);
  background: var(--color-surface);
  animation: rise var(--motion-base) var(--ease-out) backwards;
  transition: transform var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) var(--ease-out);
}

.quick-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 20px rgba(0, 0, 0, 0.06);
}

.quick-icon {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.quick-icon svg {
  width: 20px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.quick-body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.quick-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
  white-space: nowrap;
}

.quick-badge {
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  color: #fff;
  font-size: 10px;
  font-weight: 600;
  line-height: 16px;
  text-align: center;
}

.quick-desc {
  font-size: 12px;
  color: var(--color-label-secondary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.section {
  margin-top: 28px;
}

.section-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-3);
}

.section-head h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.2px;
  color: var(--color-label);
}

.section-more {
  font-size: 15px;
  color: var(--color-brand);
}

.cat-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
}

.cat-card {
  padding: var(--space-4);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}

.cat-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
  margin-bottom: 10px;
}

.cat-children {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.cat-chip {
  padding: 6px 12px;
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

.cat-chip:hover {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.product-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-3);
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

.badge {
  position: absolute;
  top: 8px;
  left: 8px;
  padding: 3px 8px;
  border-radius: 8px;
  background: rgba(255, 149, 0, 0.16);
  color: #c86a00;
  font-size: 11px;
  font-weight: 600;
}

.card-body {
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;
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
  flex-wrap: wrap;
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

.group-chip {
  padding: 2px 6px;
  border-radius: 6px;
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
  font-size: 11px;
}

.meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--color-label-secondary);
}

.meta-tag {
  color: #1f9d63;
}

.empty-block {
  padding: 40px 0;
  border-radius: var(--radius-card);
  background: var(--color-surface);
  text-align: center;
  color: var(--color-label-secondary);
  font-size: 14px;
}

.skeleton-card {
  padding: var(--space-4);
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.product-card.skeleton-card {
  padding: 0;
  animation: none;
}

.product-card.skeleton-card .thumb.sk {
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

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
}

.w70 {
  width: 70%;
}

.w90 {
  width: 90%;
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
  .quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .product-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .page-title h1 {
    font-size: 28px;
  }

  .quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .cat-list {
    grid-template-columns: 1fr;
  }

  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
