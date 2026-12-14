<script setup>
import IosSegmented from '@/components/IosSegmented.vue'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCategories, getSpuList } from '@/api/spu'
import { searchShops } from '@/api/shop'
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
const relatedShops = ref([])
const brokenShopLogos = ref(new Set())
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

async function fetchRelatedShops(keyword) {
  if (!keyword) {
    relatedShops.value = []
    return
  }
  try {
    const data = await searchShops({ keyword, page: 1, size: 4 })
    relatedShops.value = data?.records || []
  } catch (e) {
    relatedShops.value = []
  }
}

function markShopLogoBroken(id) {
  brokenShopLogos.value.add(id)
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
    fetchRelatedShops(query.keyword)
  },
  { immediate: true }
)

loadCategories()
</script>

<template>
  <div class="product-list-page">
    <header class="page-head">
      <h1>{{ resultTitle }}</h1>
      <p class="page-subtitle">
        <span v-if="total > 0">共 {{ total }} 件商品</span>
        <span v-else>精选好物 · 拼团优惠 · 极速发货</span>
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
        placeholder="搜索商品或店铺"
        aria-label="搜索商品或店铺"
        @keyup.enter="handleSearch"
      />
      <button v-if="keywordInput" type="button" class="search-action" @click="handleSearch">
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

    <section v-if="route.query.keyword && relatedShops.length" class="shop-result">
      <div class="shop-result-head">
        <h2>相关店铺</h2>
        <span>找到 {{ relatedShops.length }} 家店铺</span>
      </div>
      <div class="shop-grid">
        <router-link
          v-for="shop in relatedShops"
          :key="shop.id"
          :to="`/shops/${shop.id}`"
          class="shop-card"
        >
          <span class="shop-logo">
            <img
              v-if="shop.logo && !brokenShopLogos.has(shop.id)"
              :src="shop.logo"
              :alt="shop.shopName"
              @error="markShopLogoBroken(shop.id)"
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
    </section>

    <div class="layout">
      <aside class="sidebar">
        <div class="side-card">
          <div class="side-head">
            <span>商品分类</span>
            <button type="button" class="side-all" @click="clearCategory">全部</button>
          </div>
          <el-tree
            ref="treeRef"
            class="cat-tree"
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
        <IosSegmented
    aria-label="排序方式"
    :model-value="sort"
    :options="sortOptions"
    @update:model-value="changeSort"
  />

        <div class="filter-card">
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
            <span class="filter-sep">–</span>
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
            <span class="filter-sep">–</span>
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
            v-for="(item, index) in list"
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

.shop-result {
  margin-top: var(--space-4);
  padding: var(--space-4);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}

.shop-result-head {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
  margin-bottom: var(--space-3);
}

.shop-result-head h2 {
  margin: 0;
  font-size: 17px;
  color: var(--color-label);
}

.shop-result-head span {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.shop-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
}

.shop-card {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-3);
  border-radius: 12px;
  background: var(--color-bg);
  text-decoration: none;
  transition: background-color var(--motion-fast) var(--ease-out);
}

.shop-card:hover {
  background: #ececf1;
}

.shop-logo {
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border-radius: 12px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-size: 18px;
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
  gap: 4px;
}

.shop-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.shop-count {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.shop-enter {
  flex-shrink: 0;
  font-size: 12px;
  color: var(--color-brand);
}

.layout {
  display: flex;
  align-items: flex-start;
  gap: var(--space-4);
  margin-top: var(--space-5);
}

.sidebar {
  width: 240px;
  flex-shrink: 0;
}

.side-card {
  padding: var(--space-4);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}

.side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--space-3);
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
}

.side-all {
  padding: 0;
  border: none;
  background: none;
  color: var(--color-brand);
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
}

.cat-tree {
  --el-tree-node-hover-bg-color: var(--color-bg);
  background: transparent;
  color: var(--color-label);
}

.cat-tree :deep(.el-tree-node__content) {
  height: 36px;
  border-radius: 8px;
  padding-right: var(--space-2);
  transition: background-color var(--motion-fast) var(--ease-out);
}

.cat-tree :deep(.el-tree-node.is-current > .el-tree-node__content) {
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-weight: 600;
}

.category-tip {
  margin: var(--space-2) 0 0;
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.content {
  flex: 1;
  min-width: 0;
}


.filter-card {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-3) var(--space-5);
  margin-top: var(--space-3);
  padding: var(--space-4);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}

.filter-row {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.filter-label {
  font-size: 14px;
  color: var(--color-label-secondary);
}

.filter-input {
  width: 96px;
}

.filter-input :deep(.el-input__wrapper) {
  padding: 1px 10px;
  border-radius: 10px;
  background: var(--color-bg);
  box-shadow: none;
}

.filter-input :deep(.el-input__inner) {
  height: 32px;
}

.filter-sep {
  color: var(--color-label-tertiary);
}

.filter-unit {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.filter-actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-left: auto;
}

.filter-apply {
  height: 34px;
  padding: 0 16px;
  border: none;
  border-radius: 10px;
  background: var(--color-brand);
  color: #fff;
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out);
}

.filter-apply:hover {
  opacity: 0.88;
}

.filter-reset {
  height: 34px;
  padding: 0 14px;
  border: none;
  border-radius: 10px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out);
}

.filter-reset:hover {
  background: #e9e9ee;
}

.grid {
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

.empty-wrap {
  margin-top: var(--space-4);
  padding: var(--space-6) 0;
  border-radius: var(--radius-card);
  background: var(--color-surface);
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: var(--space-5);
}

.pager :deep(.el-pagination) {
  --el-pagination-button-bg-color: transparent;
  --el-pagination-hover-color: var(--color-brand);
  --el-pagination-font-size: 14px;
  flex-wrap: wrap;
  justify-content: center;
  gap: var(--space-1);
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

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
}

.w90 {
  width: 90%;
}



@media (max-width: 1024px) {
  .grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (min-width: 1025px) {
  .side-card {
    position: sticky;
    top: 72px;
  }
}

@media (max-width: 768px) {
  .page-head h1 {
    font-size: 28px;
  }

  .layout {
    flex-direction: column;
    gap: var(--space-3);
  }

  .sidebar {
    width: 100%;
  }

  .cat-tree {
    max-height: 240px;
    overflow-y: auto;
  }

  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .shop-grid {
    grid-template-columns: 1fr;
  }

  .filter-actions {
    width: 100%;
    margin-left: 0;
  }

  .filter-apply,
  .filter-reset {
    flex: 1;
  }
}
</style>
