<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminSpus, updateAdminSpuStatus } from '@/api/admin/spu'
import { getAdminCategories } from '@/api/admin/category'
import { getMerchants } from '@/api/admin/merchant'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({ status: null, merchantId: null, categoryId: null })
const brokenImages = ref(new Set())
const merchants = ref([])
const categories = ref([])

const statusTabs = [
  { label: '全部', value: null },
  { label: '在售', value: 1 },
  { label: '已下架', value: 0 }
]

const categoryProps = {
  value: 'id',
  label: 'name',
  children: 'children',
  emitPath: false
}

function priceText(row) {
  if (row.minPrice == null) return '暂无报价'
  if (row.maxPrice != null && Number(row.maxPrice) > Number(row.minPrice)) {
    return `¥${row.minPrice} ~ ¥${row.maxPrice}`
  }
  return `¥${row.minPrice}`
}

async function loadOptions() {
  try {
    const [merchantData, categoryData] = await Promise.all([
      getMerchants({ page: 1, size: 100 }),
      getAdminCategories()
    ])
    merchants.value = merchantData?.records || []
    categories.value = categoryData || []
  } catch (e) {
    merchants.value = []
    categories.value = []
  }
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getAdminSpus({
      status: query.status ?? undefined,
      merchantId: query.merchantId ?? undefined,
      categoryId: query.categoryId ?? undefined,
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

function changeStatus(value) {
  if (query.status === value) return
  query.status = value
  page.value = 1
  fetchList()
}

function handleFilterChange() {
  page.value = 1
  fetchList()
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

function markBroken(id) {
  brokenImages.value.add(id)
}

async function toggleStatus(row) {
  const target = row.status === 1 ? 0 : 1
  const action = target === 1 ? '恢复上架' : '强制下架'
  try {
    await ElMessageBox.confirm(
      `确定对商品「${row.title}」执行${action}吗？`,
      '提示',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    await updateAdminSpuStatus(row.id, target)
    ElMessage.success(`${action}成功`)
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

onMounted(() => {
  loadOptions()
  fetchList()
})
</script>

<template>
  <div class="admin-spus">
    <div class="page-head">
      <div class="head-left">
        <h1>商品监督</h1>
        <span v-if="total" class="head-count">共 {{ total }} 件商品</span>
      </div>
    </div>

    <div class="toolbar panel">
      <el-select
        v-model="query.merchantId"
        class="filter-select"
        placeholder="全部店铺"
        clearable
        @change="handleFilterChange"
      >
        <el-option
          v-for="shop in merchants"
          :key="shop.id"
          :label="shop.shopName"
          :value="shop.id"
        />
      </el-select>

      <el-cascader
        v-model="query.categoryId"
        class="filter-select"
        :options="categories"
        :props="categoryProps"
        placeholder="全部分类"
        clearable
        @change="handleFilterChange"
      />

      <div class="tabs">
        <button
          v-for="tab in statusTabs"
          :key="tab.label"
          type="button"
          class="tab"
          :class="{ active: query.status === tab.value }"
          @click="changeStatus(tab.value)"
        >
          {{ tab.label }}
        </button>
      </div>
    </div>

    <div class="panel table-panel">
      <el-table v-loading="loading" :data="list" style="width: 100%">
        <el-table-column label="商品" min-width="320">
          <template #default="{ row }">
            <div class="product-cell">
              <div class="thumb">
                <img
                  v-if="row.mainImage && !brokenImages.has(row.id)"
                  :src="row.mainImage"
                  :alt="row.title"
                  @error="markBroken(row.id)"
                />
                <span v-else class="thumb-empty">暂无图片</span>
              </div>
              <div class="product-info">
                <span class="product-title">{{ row.title }}</span>
                <span class="product-id">商品编号：{{ row.id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="价格" width="180">
          <template #default="{ row }">
            <span class="price">{{ priceText(row) }}</span>
            <span v-if="row.hasGroupon && Number(row.groupPrice) > 0" class="group-chip">
              拼团 ¥{{ row.groupPrice }}
            </span>
          </template>
        </el-table-column>

        <el-table-column prop="sales" label="销量" width="90" />

        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="tag" :class="row.status === 1 ? 'on' : 'off'">
              {{ row.status === 1 ? '在售' : '已下架' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="120" align="right">
          <template #default="{ row }">
            <el-button
              link
              :type="row.status === 1 ? 'danger' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '强制下架' : '恢复上架' }}
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无商品" :image-size="70" />
        </template>
      </el-table>

      <div v-if="total > 0" class="pager">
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
  </div>
</template>

<style scoped>
.admin-spus {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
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

.filter-select {
  width: 190px;
}

.tabs {
  display: flex;
  gap: 4px;
}

.tab {
  padding: 7px 16px;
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

.table-panel {
  padding: 10px 16px 16px;
}

.product-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.thumb {
  width: 46px;
  height: 46px;
  flex-shrink: 0;
  border-radius: 8px;
  overflow: hidden;
  background: var(--color-bg);
  border: 1px solid var(--color-separator);
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.thumb-empty {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--color-label-tertiary);
  font-size: 10px;
}

.product-info {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.product-title {
  font-size: 14px;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-id {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.price {
  display: block;
  font-size: 13px;
  color: #333;
}

.group-chip {
  display: inline-block;
  margin-top: 4px;
  padding: 1px 7px;
  border-radius: 5px;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-size: 11px;
}

.tag {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
}

.tag.on {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.tag.off {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
