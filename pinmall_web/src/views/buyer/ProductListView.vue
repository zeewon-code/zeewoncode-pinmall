<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCategories, getSpuList } from '@/api/spu'
import {
  getSearchHistory,
  addSearchHistory,
  clearSearchHistory
} from '@/utils/searchHistory'

const route = useRoute()
const router = useRouter()

const categories = ref([])
const treeRef = ref(null)
const loading = ref(false)
const list = ref([])
const total = ref(0)
const keywordInput = ref('')
const sort = ref('sales')
const brokenImages = ref(new Set())
const history = ref(getSearchHistory())
const priceMinInput = ref('')
const priceMaxInput = ref('')
const salesMinInput = ref('')
const salesMaxInput = ref('')

const sortOptions = [
  { label: '销量优先', value: 'sales' },
  { label: '最新上架', value: 'newest' },
  { label: '价格从低到高', value: 'priceAsc' },
  { label: '价格从高到低', value: 'priceDesc' }
]

const currentCategoryId = computed(() => {
  const id = route.query.categoryId
  return id ? Number(id) : null
})

const page = computed(() => Number(route.query.page) || 1)
const pageSize = computed(() => Number(route.query.pageSize) || 10)

function findCategory(nodes, id) {
  for (const node of nodes) {
    if (node.id === id) return node
    const found = node.children && findCategory(node.children, id)
    if (found) return found
  }
  return null
}

const currentCategoryName = computed(() => {
  if (!currentCategoryId.value) return ''
  return findCategory(categories.value, currentCategoryId.value)?.name || ''
})

const resultTitle = computed(() => {
  if (route.query.keyword) return `“${route.query.keyword}” 的搜索结果`
  return currentCategoryName.value || '全部商品'
})

async function loadCategories() {
  try {
    categories.value = await getCategories()
  } catch (e) {
    categories.value = []
  }
}

function numberOrNull(value) {
  if (value === undefined || value === null || value === '') return null
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

function integerOrNull(value) {
  const num = numberOrNull(value)
  return num === null ? null : Math.trunc(num)
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getSpuList({
      categoryId: currentCategoryId.value,
      keyword: route.query.keyword || null,
      minPrice: numberOrNull(route.query.minPrice),
      maxPrice: numberOrNull(route.query.maxPrice),
      minSales: integerOrNull(route.query.minSales),
      maxSales: integerOrNull(route.query.maxSales),
      sort: sort.value,
      page: page.value,
      pageSize: pageSize.value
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

function updateQuery(patch) {
  const query = { ...route.query, ...patch }
  Object.keys(query).forEach((key) => {
    if (query[key] === undefined || query[key] === null || query[key] === '') {
      delete query[key]
    }
  })
  router.replace({ query })
}

function handleSearch() {
  const keyword = keywordInput.value.trim()
  if (keyword) {
    addSearchHistory(keyword)
    history.value = getSearchHistory()
  }
  updateQuery({ keyword, page: 1 })
}

function handleHistoryClick(keyword) {
  keywordInput.value = keyword
  handleSearch()
}

function handleClearHistory() {
  clearSearchHistory()
  history.value = []
}

function handleCategoryClick(node) {
  // 一级分类只用于展开，二级分类才真正筛选（后端按 category_id 精确匹配）
  if (node.level === 1) return
  updateQuery({ categoryId: node.id, page: 1 })
}

function clearCategory() {
  updateQuery({ categoryId: undefined, page: 1 })
}

function changeSort(value) {
  if (sort.value === value) return
  sort.value = value
  updateQuery({ sort: value, page: 1 })
}

function parseInputNumber(value) {
  if (value === '' || value === null || value === undefined) return null
  const num = Number(value)
  return Number.isFinite(num) ? num : NaN
}

function applyFilters() {
  const minPrice = parseInputNumber(priceMinInput.value)
  const maxPrice = parseInputNumber(priceMaxInput.value)
  const minSales = parseInputNumber(salesMinInput.value)
  const maxSales = parseInputNumber(salesMaxInput.value)

  const values = [minPrice, maxPrice, minSales, maxSales]
  if (values.some((value) => value !== null && (Number.isNaN(value) || value < 0))) {
    ElMessage.warning('请输入正确的价格或销量')
    return
  }
  if (
    (minSales !== null && !Number.isInteger(minSales)) ||
    (maxSales !== null && !Number.isInteger(maxSales))
  ) {
    ElMessage.warning('销量请输入整数')
    return
  }
  if (minPrice !== null && maxPrice !== null && minPrice > maxPrice) {
    ElMessage.warning('最低价不能大于最高价')
    return
  }
  if (minSales !== null && maxSales !== null && minSales > maxSales) {
    ElMessage.warning('最低销量不能大于最高销量')
    return
  }

  updateQuery({
    minPrice: minPrice === null ? undefined : minPrice,
    maxPrice: maxPrice === null ? undefined : maxPrice,
    minSales: minSales === null ? undefined : minSales,
    maxSales: maxSales === null ? undefined : maxSales,
    page: 1
  })
}

function resetFilters() {
  priceMinInput.value = ''
  priceMaxInput.value = ''
  salesMinInput.value = ''
  salesMaxInput.value = ''
  updateQuery({
    minPrice: undefined,
    maxPrice: undefined,
    minSales: undefined,
    maxSales: undefined,
    page: 1
  })
}

function handlePageChange(current) {
  updateQuery({ page: current })
}

function handleSizeChange(size) {
  updateQuery({ pageSize: size, page: 1 })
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

watch(
  () => route.query,
  (query) => {
    keywordInput.value = query.keyword || ''
    sort.value = query.sort || 'sales'
    priceMinInput.value = query.minPrice ?? ''
    priceMaxInput.value = query.maxPrice ?? ''
    salesMinInput.value = query.minSales ?? ''
    salesMaxInput.value = query.maxSales ?? ''
    treeRef.value?.setCurrentKey(query.categoryId ? Number(query.categoryId) : null)
    fetchList()
  },
  { immediate: true }
)

loadCategories()
</script>

<template>
  <div class="product-list-page">
    <section class="hero">
      <div class="hero-copy">
        <p class="hero-eyebrow">拼汇商城 · 好物低价</p>
        <h1>拼着买，更便宜</h1>
        <p class="hero-sub">精选好物 · 拼团优惠 · 极速发货</p>
      </div>
      <div class="hero-search">
        <input
          v-model="keywordInput"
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
    </section>

    <div class="layout">
      <aside class="sidebar">
        <div class="panel category-panel">
          <div class="panel-head">
            <span>商品分类</span>
            <button type="button" class="link-btn" @click="clearCategory">全部</button>
          </div>
          <el-tree
            ref="treeRef"
            :data="categories"
            node-key="id"
            :props="{ label: 'name', children: 'children' }"
            :current-node-key="currentCategoryId"
            highlight-current
            default-expand-all
            :expand-on-click-node="false"
            @node-click="handleCategoryClick"
          />
          <p class="category-tip">点击二级分类筛选商品</p>
        </div>
      </aside>

      <section class="content">
        <div class="content-head">
          <div class="result-info">
            <span class="result-title">{{ resultTitle }}</span>
            <span v-if="total > 0" class="result-count">共 {{ total }} 件</span>
          </div>
          <div class="sort-tabs">
            <button
              v-for="opt in sortOptions"
              :key="opt.value"
              type="button"
              class="sort-btn"
              :class="{ active: sort === opt.value }"
              @click="changeSort(opt.value)"
            >
              {{ opt.label }}
            </button>
          </div>
        </div>

        <div class="filter-panel">
          <div class="filter-row">
            <span class="filter-label">价格</span>
            <el-input
              v-model="priceMinInput"
              class="filter-input"
              type="number"
              min="0"
              placeholder="最低价"
              @keyup.enter="applyFilters"
            />
            <span class="filter-sep">-</span>
            <el-input
              v-model="priceMaxInput"
              class="filter-input"
              type="number"
              min="0"
              placeholder="最高价"
              @keyup.enter="applyFilters"
            />
            <span class="filter-unit">元</span>
          </div>
          <div class="filter-row">
            <span class="filter-label">销量</span>
            <el-input
              v-model="salesMinInput"
              class="filter-input"
              type="number"
              min="0"
              placeholder="最低销量"
              @keyup.enter="applyFilters"
            />
            <span class="filter-sep">-</span>
            <el-input
              v-model="salesMaxInput"
              class="filter-input"
              type="number"
              min="0"
              placeholder="最高销量"
              @keyup.enter="applyFilters"
            />
            <span class="filter-unit">件</span>
          </div>
          <div class="filter-actions">
            <button type="button" class="filter-apply" @click="applyFilters">应用筛选</button>
            <button type="button" class="filter-reset" @click="resetFilters">重置</button>
          </div>
        </div>

        <div v-if="loading && !list.length" class="grid">
          <div v-for="n in 8" :key="n" class="product-card skeleton-card">
            <div class="thumb sk"></div>
            <div class="card-body">
              <div class="sk sk-line w90" />
              <div class="sk sk-line w60" />
              <div class="sk sk-line w40" />
            </div>
          </div>
        </div>

        <div v-else-if="list.length" class="grid">
          <router-link
            v-for="item in list"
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
              <div v-else class="thumb-empty">
                <span class="ph-icon" />
                <span>暂无图片</span>
              </div>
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

        <div v-else-if="!loading" class="empty-wrap">
          <el-empty description="没有找到相关商品" />
        </div>

        <div v-if="total > 0" class="pager">
          <el-pagination
            background
            layout="total, sizes, prev, pager, next, jumper"
            :total="total"
            :current-page="page"
            :page-size="pageSize"
            :page-sizes="[10, 20, 40]"
            @current-change="handlePageChange"
            @size-change="handleSizeChange"
          />
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.product-list-page {
  width: 100%;
}

/* 顶部搜索横幅 */
.hero {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 30px 36px;
  margin-bottom: 20px;
  border-radius: 16px;
  color: #fff;
  background: linear-gradient(120deg, #ff7a45 0%, #e02e24 55%, #c31c13 100%);
  box-shadow: 0 12px 28px rgba(224, 46, 36, 0.22);
}

.hero::before,
.hero::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.12);
  pointer-events: none;
}

.hero::before {
  width: 220px;
  height: 220px;
  right: 18%;
  top: -120px;
}

.hero::after {
  width: 140px;
  height: 140px;
  right: -30px;
  bottom: -70px;
}

.hero-copy {
  position: relative;
  z-index: 1;
}

.hero-eyebrow {
  margin: 0 0 6px;
  font-size: 12px;
  letter-spacing: 2px;
  opacity: 0.85;
}

.hero-copy h1 {
  margin: 0;
  font-size: 28px;
  line-height: 1.2;
  letter-spacing: 1px;
}

.hero-sub {
  margin: 8px 0 0;
  font-size: 13px;
  opacity: 0.85;
}

.hero-search {
  position: relative;
  z-index: 1;
  width: 360px;
  height: 46px;
  padding: 4px;
  display: flex;
  align-items: center;
  background: #fff;
  border-radius: 999px;
  box-shadow: 0 8px 20px rgba(0, 0, 0, 0.12);
}

.hero-search input {
  flex: 1;
  min-width: 0;
  height: 100%;
  padding: 0 18px;
  border: none;
  outline: none;
  background: transparent;
  font-size: 14px;
  color: #333;
}

.hero-search input::placeholder {
  color: #bbb;
}

.search-btn {
  height: 38px;
  padding: 0 26px;
  border: none;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity 0.2s;
}

.search-btn:hover {
  opacity: 0.9;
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

/* 主体布局 */
.layout {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.sidebar {
  width: 210px;
  flex-shrink: 0;
  position: sticky;
  top: 84px;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.category-panel {
  padding: 18px 14px 14px;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 6px 12px;
  font-size: 15px;
  font-weight: 600;
  color: #222;
}

.link-btn {
  border: none;
  background: none;
  padding: 0;
  font-size: 13px;
  color: #999;
  cursor: pointer;
  transition: color 0.2s;
}

.link-btn:hover {
  color: #e02e24;
}

.category-tip {
  margin: 12px 6px 0;
  padding-top: 12px;
  border-top: 1px dashed #f0f0f0;
  font-size: 12px;
  color: #bbb;
}

/* 分类树 */
.category-panel :deep(.el-tree) {
  background: transparent;
  --el-tree-node-hover-bg-color: #fff5f3;
}

.category-panel :deep(.el-tree-node__content) {
  height: 36px;
  border-radius: 8px;
  padding-right: 8px;
  font-size: 14px;
  color: #555;
}

.category-panel :deep(.el-tree-node__content:hover) {
  color: #e02e24;
}

.category-panel :deep(.el-tree-node.is-current > .el-tree-node__content) {
  background: #fff1f0;
  color: #e02e24;
  font-weight: 600;
}

/* 右侧内容 */
.content {
  flex: 1;
  min-width: 0;
}

.content-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 10px 16px;
  margin-bottom: 16px;
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.result-info {
  display: flex;
  align-items: baseline;
  gap: 10px;
  min-width: 0;
}

.result-title {
  font-size: 15px;
  font-weight: 600;
  color: #222;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.result-count {
  flex-shrink: 0;
  font-size: 12px;
  color: #999;
}

.sort-tabs {
  display: flex;
  gap: 4px;
  flex-shrink: 0;
}

.sort-btn {
  padding: 7px 13px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: #666;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.sort-btn:hover {
  color: #e02e24;
  background: #fff5f3;
}

.sort-btn.active {
  color: #e02e24;
  background: #fff1f0;
  font-weight: 600;
}

/* 价格 / 销量筛选 */
.filter-panel {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px 20px;
  padding: 12px 16px;
  margin-bottom: 16px;
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.filter-label {
  font-size: 13px;
  font-weight: 600;
  color: #555;
  white-space: nowrap;
}

.filter-input {
  width: 110px;
}

.filter-input :deep(.el-input__wrapper) {
  padding: 0 10px;
}

.filter-sep {
  color: #bbb;
}

.filter-unit {
  font-size: 12px;
  color: #999;
}

.filter-actions {
  display: flex;
  gap: 8px;
  margin-left: auto;
}

.filter-apply {
  height: 32px;
  padding: 0 18px;
  border: none;
  border-radius: 8px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity 0.2s;
}

.filter-apply:hover {
  opacity: 0.9;
}

.filter-reset {
  height: 32px;
  padding: 0 16px;
  border: 1px solid #e8e8e8;
  border-radius: 8px;
  background: #fff;
  color: #666;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.filter-reset:hover {
  border-color: #ffc9c0;
  color: #e02e24;
}

/* 商品卡片 */
.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(206px, 1fr));
  gap: 16px;
}

.product-card {
  display: block;
  background: #fff;
  border-radius: 14px;
  overflow: hidden;
  border: 1px solid #f2f2f2;
  transition: transform 0.25s, box-shadow 0.25s, border-color 0.25s;
}

.product-card:hover {
  transform: translateY(-4px);
  border-color: #ffe0db;
  box-shadow: 0 14px 28px rgba(224, 46, 36, 0.1);
}

.thumb {
  position: relative;
  width: 100%;
  aspect-ratio: 1 / 1;
  background: #f7f8fa;
  overflow: hidden;
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.35s;
}

.product-card:hover .thumb img {
  transform: scale(1.05);
}

.thumb-empty {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #c0c4cc;
  font-size: 12px;
  background: linear-gradient(135deg, #fafbfc, #f2f3f5);
}

.ph-icon {
  width: 34px;
  height: 28px;
  border: 2px solid #d9dde3;
  border-radius: 6px;
  position: relative;
}

.ph-icon::before {
  content: '';
  position: absolute;
  left: 4px;
  bottom: 4px;
  width: 10px;
  height: 10px;
  background: #d9dde3;
  clip-path: polygon(50% 0, 100% 100%, 0 100%);
}

.ph-icon::after {
  content: '';
  position: absolute;
  right: 5px;
  top: 5px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #d9dde3;
}

.badge {
  position: absolute;
  top: 10px;
  left: 10px;
  padding: 3px 9px;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  box-shadow: 0 4px 10px rgba(224, 46, 36, 0.3);
}

.card-body {
  padding: 12px 14px 14px;
}

.title {
  font-size: 14px;
  line-height: 20px;
  height: 40px;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  color: #333;
}

.price-row {
  margin-top: 10px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.price {
  color: #e02e24;
  font-size: 20px;
  font-weight: 700;
  line-height: 1;
}

.price i {
  font-style: normal;
  font-size: 13px;
  font-weight: 600;
  margin-right: 1px;
}

.group-chip {
  padding: 2px 7px;
  border-radius: 6px;
  background: #fff1f0;
  color: #e02e24;
  font-size: 11px;
  font-weight: 500;
}

.meta {
  margin-top: 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: #a8abb2;
  font-size: 12px;
}

.meta-tag {
  padding: 1px 6px;
  border-radius: 4px;
  border: 1px solid #ffe3df;
  color: #f0654f;
  font-size: 11px;
}

/* 骨架屏 */
.skeleton-card {
  pointer-events: none;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.skeleton-card .thumb {
  border-radius: 0;
}

.sk-line {
  height: 12px;
  border-radius: 6px;
  margin-bottom: 10px;
}

.w90 {
  width: 90%;
}

.w60 {
  width: 60%;
}

.w40 {
  width: 40%;
}

@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

.empty-wrap {
  background: #fff;
  border-radius: 14px;
  padding: 40px 0;
  border: 1px solid #f2f2f2;
}

.pager {
  margin-top: 24px;
  display: flex;
  justify-content: center;
}

@media (max-width: 768px) {
  .hero {
    flex-direction: column;
    align-items: stretch;
    padding: 24px;
  }

  .hero-search {
    width: 100%;
  }

  .layout {
    flex-direction: column;
  }

  .sidebar {
    width: 100%;
    position: static;
  }

  .content-head {
    flex-direction: column;
    align-items: flex-start;
    gap: 10px;
  }

  .sort-tabs {
    flex-wrap: wrap;
  }

  .filter-panel {
    align-items: flex-start;
  }

  .filter-input {
    width: 96px;
  }

  .filter-actions {
    width: 100%;
    margin-left: 0;
  }
}
</style>
