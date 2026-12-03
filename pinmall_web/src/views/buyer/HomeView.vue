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
  { title: '我的订单', desc: '全部订单', to: '/orders' },
  { title: '购物车', desc: '待结算商品', to: '/cart' },
  { title: '退款/售后', desc: '退款进度', to: '/orders/refunds' },
  {
    title: '消息中心',
    desc: '通知消息',
    to: '/messages',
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
    <section class="hero">
      <div class="hero-copy">
        <p class="hero-eyebrow">拼汇商城 · 好物低价</p>
        <h1>{{ greeting }}，{{ welcomeName }}</h1>
        <p class="hero-sub">拼着买，更便宜 · 精选好物 · 极速发货</p>
        <div class="hero-search">
          <input
            v-model="keyword"
            type="text"
            placeholder="搜索你想买的商品"
            @keyup.enter="handleSearch"
          />
          <button type="button" class="search-btn" @click="handleSearch">搜索</button>
        </div>
        <div v-if="history.length" class="search-history">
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
      </div>

      <div class="hero-links">
        <router-link
          v-for="link in quickLinks"
          :key="link.to"
          :to="link.to"
          class="quick-card"
        >
          <span class="quick-title">
            {{ link.title }}
            <span v-if="link.badge" class="quick-badge">
              {{ link.badge > 99 ? '99+' : link.badge }}
            </span>
          </span>
          <span class="quick-desc">{{ link.desc }}</span>
        </router-link>
      </div>
    </section>

    <section class="section">
      <div class="section-head">
        <div class="head-title">
          <span class="head-bar" />
          <h2>分类专区</h2>
        </div>
        <router-link to="/products" class="head-more">全部商品 →</router-link>
      </div>

      <div v-if="categoryLoading" class="cat-grid">
        <div v-for="n in 4" :key="n" class="cat-card skeleton-card">
          <div class="sk sk-line w40" />
          <div class="sk sk-line w70" />
        </div>
      </div>

      <div v-else-if="categories.length" class="cat-grid">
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

      <div v-else class="panel empty-block">暂无分类</div>
    </section>

    <section class="section">
      <div class="section-head">
        <div class="head-title">
          <span class="head-bar" />
          <h2>猜你喜欢</h2>
        </div>
        <router-link to="/products" class="head-more">更多好物 →</router-link>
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
          v-for="item in products"
          :key="item.id"
          :to="`/spu/${item.id}`"
          class="product-card"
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

      <div v-else class="panel empty-block">暂无商品</div>
    </section>
  </div>
</template>

<style scoped>
.home-page {
  width: 100%;
}

.hero {
  display: flex;
  gap: 24px;
  align-items: stretch;
  padding: 30px 32px;
  margin-bottom: 20px;
  border-radius: 18px;
  background: linear-gradient(120deg, #ff7a45, #e02e24 65%);
  color: #fff;
  box-shadow: 0 14px 30px rgba(224, 46, 36, 0.22);
}

.hero-copy {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.hero-eyebrow {
  margin: 0;
  font-size: 12px;
  letter-spacing: 2px;
  opacity: 0.85;
}

.hero-copy h1 {
  margin: 10px 0 0;
  font-size: 30px;
  letter-spacing: 0.5px;
}

.hero-sub {
  margin: 10px 0 0;
  font-size: 13px;
  opacity: 0.9;
}

.hero-search {
  display: flex;
  max-width: 440px;
  margin-top: 20px;
  border-radius: 999px;
  overflow: hidden;
  background: #fff;
  box-shadow: 0 8px 20px rgba(0, 0, 0, 0.12);
}

.hero-search input {
  flex: 1;
  min-width: 0;
  height: 42px;
  padding: 0 18px;
  border: none;
  outline: none;
  font-size: 14px;
  color: #333;
}

.hero-search input::placeholder {
  color: #bbb;
}

.search-btn {
  height: 42px;
  padding: 0 26px;
  border: none;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.search-btn:hover {
  filter: brightness(1.05);
}

.search-history {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 12px;
}

.history-label {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.75);
}

.history-chip {
  padding: 3px 12px;
  border: 1px solid rgba(255, 255, 255, 0.35);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  color: #fff;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
}

.history-chip:hover {
  background: rgba(255, 255, 255, 0.26);
}

.history-clear {
  border: none;
  background: transparent;
  color: rgba(255, 255, 255, 0.7);
  font-size: 12px;
  cursor: pointer;
  text-decoration: underline;
}

.hero-links {
  flex-shrink: 0;
  display: grid;
  grid-template-columns: repeat(2, 120px);
  gap: 12px;
}

.quick-card {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 6px;
  padding: 14px 16px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.28);
  color: #fff;
  backdrop-filter: blur(4px);
  transition: all 0.2s;
}

.quick-card:hover {
  background: rgba(255, 255, 255, 0.24);
  transform: translateY(-2px);
}

.quick-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  font-weight: 600;
}

.quick-badge {
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 999px;
  background: #fff;
  color: #e02e24;
  font-size: 10px;
  line-height: 16px;
  text-align: center;
  font-weight: 700;
}

.quick-desc {
  font-size: 11px;
  opacity: 0.85;
}

.section {
  margin-bottom: 22px;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 14px;
}

.head-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.head-bar {
  width: 4px;
  height: 18px;
  border-radius: 2px;
  background: linear-gradient(180deg, #ff6a3d, #e02e24);
}

.section-head h2 {
  margin: 0;
  font-size: 19px;
  color: #222;
}

.head-more {
  font-size: 13px;
  color: #e02e24;
}

.head-more:hover {
  text-decoration: underline;
}

.cat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.cat-card {
  padding: 18px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
  transition: all 0.2s;
}

.cat-card:hover {
  border-color: #ffd0c9;
  box-shadow: 0 8px 22px rgba(224, 46, 36, 0.1);
  transform: translateY(-2px);
}

.cat-title {
  font-size: 15px;
  font-weight: 600;
  color: #333;
  padding-bottom: 12px;
  margin-bottom: 12px;
  border-bottom: 1px dashed #f0f0f0;
}

.cat-children {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.cat-chip {
  padding: 5px 12px;
  border: none;
  border-radius: 999px;
  background: #f7f8fa;
  color: #666;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
}

.cat-chip:hover {
  background: #fff1f0;
  color: #e02e24;
}

.product-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.product-card {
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
  transition: transform 0.3s;
}

.product-card:hover .thumb img {
  transform: scale(1.04);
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

.badge {
  position: absolute;
  top: 10px;
  left: 10px;
  padding: 2px 9px;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 11px;
  font-weight: 600;
}

.card-body {
  padding: 12px 14px 14px;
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
  gap: 8px;
  flex-wrap: wrap;
}

.price {
  font-size: 19px;
  font-weight: 700;
  color: #e02e24;
}

.price i {
  font-style: normal;
  font-size: 12px;
  margin-right: 1px;
}

.group-chip {
  padding: 2px 8px;
  border-radius: 6px;
  background: #fff1f0;
  color: #e02e24;
  font-size: 11px;
}

.meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: #a8abb2;
}

.meta-tag {
  padding: 1px 7px;
  border-radius: 5px;
  background: #edf9f1;
  color: #1f9d63;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.empty-block {
  padding: 36px 0;
  text-align: center;
  color: #909399;
  font-size: 13px;
}

.skeleton-card {
  padding: 18px;
}

.product-card.skeleton-card {
  padding: 0;
}

.product-card.skeleton-card .card-body {
  padding: 14px;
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

@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

@media (max-width: 1024px) {
  .hero {
    flex-direction: column;
  }

  .hero-links {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }

  .cat-grid,
  .product-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .hero {
    padding: 22px;
  }

  .hero-copy h1 {
    font-size: 24px;
  }

  .hero-links {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .cat-grid,
  .product-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
