<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMerchants,
  updateMerchantStatus,
  approveMerchant,
  rejectMerchant
} from '@/api/admin/merchant'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({ auditStatus: null, keyword: '' })
const brokenLogos = ref(new Set())

const rejectVisible = ref(false)
const rejecting = ref(false)
const rejectTarget = ref(null)
const rejectRemark = ref('')

const auditTabs = [
  { label: '全部', value: null },
  { label: '待审核', value: 0 },
  { label: '已通过', value: 1 },
  { label: '已拒绝', value: 2 }
]

async function fetchList() {
  loading.value = true
  try {
    const data = await getMerchants({
      auditStatus: query.auditStatus ?? undefined,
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

function changeAuditStatus(value) {
  if (query.auditStatus === value) return
  query.auditStatus = value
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

async function handleApprove(row) {
  try {
    await ElMessageBox.confirm(`确定通过店铺「${row.shopName}」的开店申请吗？`, '审核通过', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await approveMerchant(row.id)
    ElMessage.success('已通过审核，等待买家确认开店')
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

function openReject(row) {
  rejectTarget.value = row
  rejectRemark.value = ''
  rejectVisible.value = true
}

async function submitReject() {
  if (!rejectRemark.value.trim()) {
    ElMessage.warning('请填写拒绝原因')
    return
  }
  rejecting.value = true
  try {
    await rejectMerchant(rejectTarget.value.id, { remark: rejectRemark.value.trim() })
    ElMessage.success('已拒绝开店申请')
    rejectVisible.value = false
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    rejecting.value = false
  }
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
          v-for="tab in auditTabs"
          :key="tab.label"
          type="button"
          class="tab"
          :class="{ active: query.auditStatus === tab.value }"
          @click="changeAuditStatus(tab.value)"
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
                <span class="shop-id">店铺编号：{{ row.id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="店主编号" width="120">
          <template #default="{ row }">{{ row.userId }}</template>
        </el-table-column>

        <el-table-column label="审核状态" width="120">
          <template #default="{ row }">
            <span
              class="tag"
              :class="row.auditStatus === 1 ? 'on' : row.auditStatus === 2 ? 'reject' : 'pending'"
            >
              {{ row.auditStatus === 1 ? '已通过' : row.auditStatus === 2 ? '已拒绝' : '待审核' }}
            </span>
            <div v-if="row.auditStatus === 2 && row.auditRemark" class="audit-remark">
              {{ row.auditRemark }}
            </div>
          </template>
        </el-table-column>

        <el-table-column label="营业状态" width="110">
          <template #default="{ row }">
            <span class="tag" :class="row.status === 1 ? 'on' : 'off'">
              {{ row.status === 1 ? '营业中' : '未营业' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="170" align="right">
          <template #default="{ row }">
            <template v-if="row.auditStatus === 0">
              <el-button link type="success" @click="handleApprove(row)">通过</el-button>
              <el-button link type="danger" @click="openReject(row)">拒绝</el-button>
            </template>
            <template v-else-if="row.auditStatus === 1">
              <el-button
                v-if="row.status === 1"
                link
                type="danger"
                @click="toggleStatus(row)"
              >
                强制关店
              </el-button>
              <span v-else class="wait-tip">待买家开店</span>
            </template>
            <span v-else class="wait-tip">—</span>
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

    <el-dialog v-model="rejectVisible" title="拒绝开店申请" width="440px" append-to-body>
      <p class="reject-tip">店铺：{{ rejectTarget?.shopName }}</p>
      <el-input
        v-model="rejectRemark"
        type="textarea"
        :rows="3"
        maxlength="255"
        show-word-limit
        placeholder="请填写拒绝原因，将通知给申请人"
      />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="submitReject">确认拒绝</el-button>
      </template>
    </el-dialog>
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
  background: linear-gradient(135deg, #7fb1ff, var(--color-info));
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
  color: var(--color-label-secondary);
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

.tag.pending {
  background: #fff7e6;
  color: #d48806;
}

.tag.reject {
  background: #fef0f0;
  color: var(--color-brand);
}

.audit-remark {
  margin-top: 4px;
  font-size: 11px;
  color: var(--color-label-secondary);
  white-space: normal;
  word-break: break-all;
}

.wait-tip {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.reject-tip {
  margin: 0 0 12px;
  font-size: 13px;
  color: #666;
}

.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
