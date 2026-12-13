<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMyGroupons,
  cancelGrouponByLeader,
  cancelGroupon
} from '@/api/groupon'

const router = useRouter()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const activeTab = ref(null)

const statusTabs = [
  { label: '全部', value: null },
  { label: '拼团中', value: 0 },
  { label: '已成团', value: 1 },
  { label: '已失败', value: 2 },
  { label: '已取消', value: 3 }
]

const statusText = { 0: '拼团中', 1: '已成团', 2: '拼团失败', 3: '已取消' }

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function progressPercent(row) {
  const target = Number(row.targetCount) || 0
  if (!target) return 0
  return Math.min(100, Math.round((Number(row.currentCount) / target) * 100))
}

function canCancel(row) {
  return row.status === 0 && Number(row.currentCount) < Number(row.targetCount)
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getMyGroupons({ page: page.value, size: size.value })
    list.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function changeTab(value) {
  activeTab.value = value
}

function filteredList() {
  if (activeTab.value === null) return list.value
  return list.value.filter((row) => row.status === activeTab.value)
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

async function handleCancel(row) {
  const isLeader = row.role === 1
  try {
    await ElMessageBox.confirm(
      isLeader
        ? '取消后该团将解散，所有团员订单都会被取消，确定取消吗？'
        : '确定退出该拼团吗？退出后订单会被取消。',
      '提示',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    if (isLeader) {
      await cancelGrouponByLeader(row.instanceId)
    } else {
      await cancelGroupon(row.instanceId)
    }
    ElMessage.success(isLeader ? '拼团已取消' : '已退出拼团')
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="my-groupons">
    <div class="page-head">
      <div class="head-left">
        <h1>我的拼团</h1>
        <span v-if="total" class="head-count">共 {{ total }} 个团</span>
      </div>
      <router-link to="/products" class="more-link">去逛逛 →</router-link>
    </div>

    <div class="status-tabs">
      <button
        v-for="tab in statusTabs"
        :key="tab.label"
        type="button"
        class="status-tab"
        :class="{ active: activeTab === tab.value }"
        @click="changeTab(tab.value)"
      >
        {{ tab.label }}
      </button>
    </div>

    <div v-if="loading" class="groupon-list">
      <div v-for="n in 3" :key="n" class="panel groupon-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-line w60" />
      </div>
    </div>

    <div v-else-if="filteredList().length" class="groupon-list">
      <div v-for="row in filteredList()" :key="row.instanceId" class="panel groupon-card">
        <div class="card-head">
          <div class="head-meta">
            <span class="role-tag" :class="row.role === 1 ? 'leader' : 'member'">
              {{ row.role === 1 ? '我开的团' : '我参与的团' }}
            </span>
            <span class="groupon-title">{{ row.spuTitle || '拼团商品' }}</span>
          </div>
          <span class="status-tag" :class="`status-${row.status}`">
            {{ statusText[row.status] || '未知' }}
          </span>
        </div>

        <div class="card-body">
          <div class="progress-row">
            <span class="count-text">
              {{ row.currentCount }} / {{ row.targetCount }} 人
            </span>
            <div class="progress-bar">
              <div class="progress-fill" :style="{ width: `${progressPercent(row)}%` }" />
            </div>
            <span class="remain-text">
              {{ row.status === 0 ? `还差 ${row.remainCount ?? 0} 人` : '' }}
            </span>
          </div>

          <div class="info-row">
            <span class="info-label">团长</span>
            <span class="info-value">{{ row.leaderNickname || '-' }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">拼团价</span>
            <span class="info-value price">¥{{ row.groupPrice }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">到期时间</span>
            <span class="info-value">{{ formatDate(row.expireAt) }}</span>
          </div>
          <div v-if="row.orderNo" class="info-row">
            <span class="info-label">订单号</span>
            <span class="info-value">{{ row.orderNo }}</span>
          </div>
        </div>

        <div class="card-foot">
          <span class="foot-tip">
            {{
              row.status === 0
                ? '邀请好友参团，人齐后自动成团发货'
                : row.status === 2
                  ? '拼团未成功，订单已取消并退款'
                  : row.status === 3
                    ? '拼团已取消'
                    : ''
            }}
          </span>
          <div class="foot-actions">
            <button
              v-if="canCancel(row)"
              type="button"
              class="btn btn-plain"
              @click="handleCancel(row)"
            >
              {{ row.role === 1 ? '取消拼团' : '退出拼团' }}
            </button>
            <button
              type="button"
              class="btn btn-ghost"
              :disabled="!row.orderId"
              @click="row.orderId && router.push(`/orders/${row.orderId}`)"
            >
              查看订单
            </button>
          </div>
        </div>
      </div>

      <div v-if="total > size" class="pager">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :page-size="size"
          :current-page="page"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <div v-else class="panel empty-panel">
      <el-empty description="还没有拼团记录">
        <router-link to="/products">
          <el-button type="danger" round>去拼团</el-button>
        </router-link>
      </el-empty>
    </div>
  </div>
</template>

<style scoped>
.my-groupons {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: baseline;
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

.more-link {
  font-size: 13px;
  color: #e02e24;
}

.more-link:hover {
  text-decoration: underline;
}

.status-tabs {
  display: flex;
  gap: 4px;
  overflow-x: auto;
  padding: 8px 12px;
  margin-bottom: 16px;
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.status-tab {
  flex-shrink: 0;
  padding: 8px 18px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: #666;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s;
}

.status-tab:hover {
  color: #e02e24;
  background: #fff5f3;
}

.status-tab.active {
  color: #e02e24;
  background: #fff1f0;
  font-weight: 600;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.groupon-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.groupon-card {
  overflow: hidden;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 20px;
  background: #fffbfa;
  border-bottom: 1px dashed #f0f0f0;
}

.head-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.role-tag {
  flex-shrink: 0;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11px;
}

.role-tag.leader {
  background: #fff1f0;
  color: #e02e24;
}

.role-tag.member {
  background: #eef4ff;
  color: #2f6fed;
}

.groupon-title {
  font-size: 14px;
  font-weight: 600;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.status-tag {
  flex-shrink: 0;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
}

.status-0 {
  background: #fff7e6;
  color: #d48806;
}

.status-1 {
  background: #edf9f1;
  color: #1f9d63;
}

.status-2 {
  background: #f5f7fa;
  color: #909399;
}

.status-3 {
  background: #f5f7fa;
  color: #909399;
}

.card-body {
  padding: 14px 20px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.progress-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 4px;
}

.count-text {
  flex-shrink: 0;
  font-size: 13px;
  font-weight: 600;
  color: #333;
}

.progress-bar {
  flex: 1;
  height: 8px;
  border-radius: 999px;
  background: #f5f7fa;
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #ffb347, #e02e24);
  transition: width 0.3s;
}

.remain-text {
  flex-shrink: 0;
  min-width: 60px;
  text-align: right;
  font-size: 12px;
  color: #e02e24;
}

.info-row {
  display: flex;
  align-items: baseline;
  gap: 12px;
  font-size: 13px;
}

.info-label {
  width: 64px;
  flex-shrink: 0;
  color: #999;
}

.info-value {
  color: #555;
  word-break: break-all;
}

.info-value.price {
  color: #e02e24;
  font-weight: 600;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 13px 20px;
  border-top: 1px dashed #f0f0f0;
  flex-wrap: wrap;
}

.foot-tip {
  font-size: 12px;
  color: #a8abb2;
}

.foot-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.btn {
  height: 32px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid transparent;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.btn-ghost {
  border-color: #e8e8e8;
  background: #fff;
  color: #666;
}

.btn-ghost:hover {
  border-color: #ffb3ab;
  color: #e02e24;
}

.btn-plain {
  border-color: #ffd0c9;
  background: #fff;
  color: #e02e24;
}

.btn-plain:hover {
  background: #fff1f0;
}

.empty-panel {
  padding: 48px 0;
}

.pager {
  margin-top: 8px;
  display: flex;
  justify-content: center;
}

.skeleton-card {
  padding: 20px;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 13px;
  border-radius: 7px;
  margin-bottom: 14px;
}

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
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
  .card-head,
  .card-foot,
  .card-body {
    padding-left: 14px;
    padding-right: 14px;
  }

  .card-foot {
    align-items: flex-start;
    flex-direction: column;
  }

  .foot-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
