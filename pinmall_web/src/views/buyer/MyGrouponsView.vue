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
    <header class="page-head">
      <h1>我的拼团</h1>
      <p class="page-subtitle">{{ total ? `共 ${total} 个团` : '拼团进度一目了然' }}</p>
    </header>

    <router-link to="/products" class="continue-link">去逛逛</router-link>

    <div class="segmented" role="tablist" aria-label="拼团状态">
      <button
        v-for="tab in statusTabs"
        :key="tab.label"
        type="button"
        role="tab"
        class="segment"
        :aria-selected="activeTab === tab.value"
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
      <article
        v-for="(row, index) in filteredList()"
        :key="row.instanceId"
        class="panel groupon-card"
        :style="{ animationDelay: `${index * 30}ms` }"
      >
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
          <div class="progress-block">
            <div class="progress-row">
              <span class="count-text">{{ row.currentCount }} / {{ row.targetCount }} 人</span>
              <span v-if="row.status === 0" class="remain-text">
                还差 {{ row.remainCount ?? 0 }} 人
              </span>
            </div>
            <div class="progress-bar">
              <div class="progress-fill" :style="{ width: `${progressPercent(row)}%` }" />
            </div>
          </div>

          <div class="info-grid">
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
              <span class="info-value mono">{{ row.orderNo }}</span>
            </div>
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
      </article>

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

.continue-link {
  display: inline-flex;
  align-items: center;
  height: 36px;
  margin-top: var(--space-2);
  color: var(--color-brand);
  font-size: 15px;
}

.segmented {
  display: flex;
  gap: 3px;
  margin-top: var(--space-2);
  padding: 3px;
  border-radius: 10px;
  background: #e3e3e8;
  overflow-x: auto;
  scrollbar-width: none;
}

.segmented::-webkit-scrollbar {
  display: none;
}

.segment {
  height: 32px;
  padding: 0 14px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 14px;
  white-space: nowrap;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) var(--ease-out);
}

.segment.active {
  background: var(--color-surface);
  color: var(--color-label);
  font-weight: 600;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.12);
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.groupon-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.groupon-card {
  padding: var(--space-4) var(--space-5);
  animation: rise var(--motion-base) var(--ease-out) backwards;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  padding-bottom: var(--space-3);
  border-bottom: 1px solid var(--color-separator);
}

.head-meta {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
}

.role-tag {
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 600;
}

.role-tag.leader {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.role-tag.member {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.groupon-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.status-tag {
  flex-shrink: 0;
  padding: 3px 10px;
  border-radius: var(--radius-pill);
  font-size: 12px;
  font-weight: 600;
}

.status-0 {
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
}

.status-1 {
  background: rgba(52, 199, 89, 0.14);
  color: #1f9d63;
}

.status-2 {
  background: rgba(255, 59, 48, 0.12);
  color: var(--color-brand);
}

.status-3 {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.card-body {
  padding: var(--space-3) 0;
}

.progress-block {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: var(--space-3) var(--space-4);
  border-radius: 14px;
  background: var(--color-bg);
}

.progress-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-2);
}

.count-text {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
  font-variant-numeric: tabular-nums;
}

.remain-text {
  font-size: 12px;
  color: #c86a00;
}

.progress-bar {
  height: 6px;
  border-radius: var(--radius-pill);
  background: rgba(120, 120, 128, 0.16);
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  transition: width var(--motion-base) var(--ease-out);
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 var(--space-5);
  margin-top: var(--space-2);
}

.info-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-2);
  padding: 8px 0;
  border-bottom: 1px solid var(--color-separator);
  font-size: 13px;
}

.info-label {
  color: var(--color-label-secondary);
}

.info-value {
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.info-value.price {
  font-weight: 600;
  color: var(--color-brand);
}

.info-value.mono {
  font-variant-numeric: tabular-nums;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-separator);
}

.foot-tip {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.foot-actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.btn {
  height: 34px;
  padding: 0 14px;
  border: none;
  border-radius: var(--radius-pill);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.btn-ghost {
  background: var(--color-bg);
  color: var(--color-label);
}

.btn-ghost:hover:not(:disabled) {
  background: #e9e9ee;
}

.btn-ghost:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.btn-plain {
  background: transparent;
  color: var(--color-label-secondary);
}

.btn-plain:hover {
  color: var(--color-brand);
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: var(--space-2);
}

.pager :deep(.el-pager li),
.pager :deep(.btn-prev),
.pager :deep(.btn-next) {
  border-radius: 8px;
}

.pager :deep(.el-pager li.is-active) {
  background: var(--color-brand);
  color: #fff;
}

.empty-panel {
  margin-top: var(--space-4);
  padding: 48px 0;
}

.skeleton-card {
  animation: none;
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

@media (max-width: 768px) {
  .page-head h1 {
    font-size: 28px;
  }

  .groupon-card {
    padding: var(--space-3) var(--space-4);
  }

  .info-grid {
    grid-template-columns: 1fr;
  }

  .card-foot {
    align-items: flex-start;
  }

  .foot-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
