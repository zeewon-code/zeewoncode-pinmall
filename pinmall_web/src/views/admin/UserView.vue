<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getUsers, updateUserStatus } from '@/api/admin/user'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({ userType: null, status: null, keyword: '' })

const typeTabs = [
  { label: '全部', value: null },
  { label: '买家', value: 1 },
  { label: '商家', value: 2 },
  { label: '管理员', value: 9 }
]

const statusTabs = [
  { label: '全部状态', value: null },
  { label: '正常', value: 1 },
  { label: '已冻结', value: 0 }
]

const typeText = { 1: '买家', 2: '商家', 9: '管理员' }
const avatarText = (row) => (row.nickname || '用').slice(0, 1)
const brokenAvatars = ref(new Set())

async function fetchList() {
  loading.value = true
  try {
    const data = await getUsers({
      userType: query.userType ?? undefined,
      status: query.status ?? undefined,
      phoneKeyword: query.keyword.trim() || undefined,
      nicknameKeyword: query.keyword.trim() || undefined,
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

function changeType(value) {
  if (query.userType === value) return
  query.userType = value
  page.value = 1
  fetchList()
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

function markAvatarBroken(id) {
  brokenAvatars.value.add(id)
}

async function toggleStatus(row) {
  const target = row.status === 1 ? 0 : 1
  const action = target === 1 ? '解冻' : '冻结'
  try {
    await ElMessageBox.confirm(
      `确定${action}用户「${row.nickname}」（${row.phone}）吗？`,
      '提示',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    await updateUserStatus(row.id, target)
    ElMessage.success(`已${action}该用户`)
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="admin-users">
    <div class="page-head">
      <div class="head-left">
        <h1>用户管理</h1>
        <span v-if="total" class="head-count">共 {{ total }} 个用户</span>
      </div>
    </div>

    <div class="toolbar panel">
      <el-input
        v-model="query.keyword"
        class="search-input"
        placeholder="搜索手机号或昵称"
        clearable
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-button type="primary" @click="handleSearch">搜索</el-button>
      <div class="tabs">
        <button
          v-for="tab in typeTabs"
          :key="tab.label"
          type="button"
          class="tab"
          :class="{ active: query.userType === tab.value }"
          @click="changeType(tab.value)"
        >
          {{ tab.label }}
        </button>
      </div>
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
        <el-table-column label="用户" min-width="220">
          <template #default="{ row }">
            <div class="user-cell">
              <div class="avatar">
                <img
                  v-if="row.avatar && !brokenAvatars.has(row.id)"
                  :src="row.avatar"
                  :alt="row.nickname"
                  @error="markAvatarBroken(row.id)"
                />
                <span v-else>{{ avatarText(row) }}</span>
              </div>
              <div class="user-info">
                <span class="user-name">{{ row.nickname }}</span>
                <span class="user-id">用户编号：{{ row.id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="phone" label="手机号" width="140" />

        <el-table-column label="角色" width="100">
          <template #default="{ row }">
            <span class="role-tag" :class="`role-${row.userType}`">
              {{ typeText[row.userType] || '未知' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="tag" :class="row.status === 1 ? 'on' : 'off'">
              {{ row.status === 1 ? '正常' : '已冻结' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="110" align="right">
          <template #default="{ row }">
            <el-button
              link
              :type="row.status === 1 ? 'danger' : 'success'"
              :disabled="row.userType === 9"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '冻结' : '解冻' }}
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无用户" :image-size="70" />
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
.admin-users {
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

.user-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.avatar {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 50%;
  overflow: hidden;
  background: linear-gradient(135deg, #7fb1ff, var(--color-info));
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.user-info {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.user-name {
  font-size: 14px;
  color: #333;
  font-weight: 500;
}

.user-id {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.role-tag {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
}

.role-1 {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.role-2 {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.role-9 {
  background: var(--color-info-tint);
  color: var(--color-info);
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
