<script setup>
import IosSegmented from '@/components/IosSegmented.vue'
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getShopDetail, getShopSpus } from '@/api/shop'

const route = useRoute()

const shop = ref(null)
const shopLoading = ref(true)
const list = ref([])
const total = ref(0)
const loading = ref(false)
const page = ref(1)
const pageSize = 12
const sort = ref('sales')
const brokenImages = ref(new Set())
const brokenLogo = ref(false)

const shopId = computed(() => Number(route.params.id))

const sortOptions = [
  { label: '销量优先', value: 'sales' },
  { label: '最新上架', value: 'newest' },
  { label: '价格从低到高', value: 'priceAsc' },
  { label: '价格从高到低', value: 'priceDesc' }
]

async function fetchShop() {
  shopLoading.value = true
  brokenLogo.value = false
  try {
    shop.value = await getShopDetail(shopId.value)
  } catch (e) {
    shop.value = null
  } finally {
    shopLoading.value = false
  }
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getShopSpus(shopId.value, {
      sort: sort.value,
      page: page.value,
      size: pageSize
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

function reload() {
  page.value = 1
  fetchShop()
  fetchList()
}

watch(shopId, reload, { immediate: true })

function changeSort(value) {
  if (sort.value === value) return
  sort.value = value
  page.value = 1
  fetchList()
}

function handlePageChange(current) {
  page.value = current
  fetchList()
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
  <div class="shop-page">
    <section v-if="shopLoading" class="panel shop-head skeleton-card">
      <div class="sk shop-logo-sk" />
      <div class="sk-line-group">
        <div class="sk sk-line w50" />
        <div class="sk sk-line w30" />
      </div>
    </section>

    <template v-else-if="shop">
      <section class="panel shop-head">
        <div class="shop-logo">
          <img
            v-if="shop.logo && !brokenLogo"
            :src="shop.logo"
            :alt="shop.shopName"
            @error="brokenLogo = true"
          />
          <span v-else>{{ (shop.shopName || '店').slice(0, 1) }}</span>
        </div>
        <div class="shop-info">
          <h1 class="shop-name">{{ shop.shopName }}</h1>
          <p class="shop-meta">在售商品 {{ shop.productCount ?? 0 }} 件</p>
        </div>
        <router-link class="shop-all-link" to="/products">逛逛其他店铺</router-link>
      </section>

      <section class="content">
        <div class="toolbar">
          <h2>店铺商品</h2>
          <IosSegmented
            aria-label="排序方式"
            :model-value="sort"
            :options="sortOptions"
            @update:model-value="changeSort"
          />
        </div>

        <div v-if="loading && !list.length" class="grid">
          <div v-for="n in 8" :key="n" class="product-card skeleton-card">
            <div class="thumb sk" />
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
              </div>
            </div>
          </router-link>
        </div>

        <div v-else-if="!loading" class="empty-wrap">
          <el-empty description="店铺暂无在售商品" />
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
      </section>
    </template>

    <div v-else class="panel empty-panel">
      <el-empty description="店铺不存在或已关闭" />
    </div>
  </div>
</template>

<style scoped>
.shop-page {
  width: 100%;
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.shop-head {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  padding: var(--space-5);
}

.shop-logo {
  width: 64px;
  height: 64px;
  flex-shrink: 0;
  border-radius: 16px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-size: 26px;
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
}

.shop-name {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.4px;
  color: var(--color-label);
}

.shop-meta {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.shop-all-link {
  flex-shrink: 0;
  padding: 8px 16px;
  border-radius: var(--radius-pill);
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 13px;
  text-decoration: none;
  transition: background-color var(--motion-fast) var(--ease-out);
}

.shop-all-link:hover {
  background: #e9e9ee;
}

.content {
  margin-top: var(--space-5);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
}

.toolbar h2 {
  margin: 0;
  font-size: 20px;
  color: var(--color-label);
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

.empty-wrap {
  margin-top: var(--space-4);
  padding: var(--space-6) 0;
  border-radius: var(--radius-card);
  background: var(--color-surface);
}

.empty-panel {
  padding: 56px 0;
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

.skeleton-card {
  padding: var(--space-5);
}

.shop-logo-sk {
  width: 64px;
  height: 64px;
  border-radius: 16px;
}

.sk-line-group {
  flex: 1;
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

.w30 {
  width: 30%;
}

.w40 {
  width: 40%;
}

.w50 {
  width: 50%;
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

@media (max-width: 768px) {
  .shop-name {
    font-size: 20px;
  }

  .shop-all-link {
    display: none;
  }

  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
