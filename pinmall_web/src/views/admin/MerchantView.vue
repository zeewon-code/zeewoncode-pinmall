<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getMerchants, updateMerchantStatus } from '@/api/admin/merchant'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({ status: null, keyword: '' })
const brokenLogos = ref(new Set())

const statusTabs = [
  { label: '全部', value: null },
  { label: '营业中', value: 1 },
  { label: '已停业', value: 0 }
]

async function fetchList() {
  loading.value = true
  try {
    const data = await getMerchants({
      status: query.status ?? undefined,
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

function changeStatus(value) {
  if (query.status === value) return
  query.status = value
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

function markLogoBroken(id) {
  brokenLogos.value.add(id)
}

async function toggleStatus(row) {
  const target = row.status === 1 ? 0 : 1
  const action = target === 1 ? '恢复营业' : '强制关店'
  try {
    await ElMessageBox.confirm(`确定对店铺「${row.shopName}」执行${action}吗？`, '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await updateMerchantStatus(row.id, target)
    ElMessage.success(`${action}成功`)
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="admin-merchants">
    <div class="page-head">
      <div class="head-left">
        <h1>店铺管理</h1>
        <span v-if="total" class="head-count">共 {{ total }} 家店铺</span>
      </div>
    </div>

    <div class="toolbar panel">
      <el-input
        v-model="query.keyword"
        class="search-input"
        placeholder="搜索店铺名称"
        clearable
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-button type="primary" @click="handleSearch">搜索</el-button>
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
        <el-table-column label="店铺" min-width="240">
          <template #default="{ row }">
            <div class="shop-cell">
              <div class="logo">
                <img
                  v-if="row.logo && !brokenLogos.has(row.id)"
                  :src="row.logo"
                  :alt="row.shopName"
                  @error="markLogoBroken(row.id)"
                />
                <span v-else>{{ (row.shopName || '店').slice(0, 1) }}</span>
              </div>
              <div class="shop-info">
                <span class="shop-name">{{ row.shopName }}</span>
                <span class="shop-id">店铺 ID：{{ row.id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="店主用户 ID" width="120">
          <template #default="{ row }">{{ row.userId }}</template>
        </el-table-column>

        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <span class="tag" :class="row.status === 1 ? 'on' : 'off'">
              {{ row.status === 1 ? '营业中' : '已停业' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="130" align="right">
          <template #default="{ row }">
            <el-button
              link
              :type="row.status === 1 ? 'danger' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '强制关店' : '恢复营业' }}
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无店铺" :image-size="70" />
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
.admin-merchants {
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
  border: 1px solid #f2f2f2;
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
  color: #2f6fed;
  background: #eef4ff;
}

.tab.active {
  color: #2f6fed;
  background: #eef4ff;
  font-weight: 600;
}

.table-panel {
  padding: 10px 16px 16px;
}

.shop-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.logo {
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  border-radius: 10px;
  overflow: hidden;
  background: linear-gradient(135deg, #7fb1ff, #2f6fed);
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.logo img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.shop-info {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.shop-name {
  font-size: 14px;
  color: #333;
  font-weight: 500;
}

.shop-id {
  font-size: 12px;
  color: #a8abb2;
}

.tag {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
}

.tag.on {
  background: #edf9f1;
  color: #1f9d63;
}

.tag.off {
  background: #f5f7fa;
  color: #909399;
}

.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
