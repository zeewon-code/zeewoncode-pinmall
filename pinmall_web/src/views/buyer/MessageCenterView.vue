<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getNotifications,
  markNotificationRead,
  markAllNotificationsRead,
  deleteNotification
} from '@/api/notification'
import { useNotificationStore } from '@/stores/notification'

const route = useRoute()
const router = useRouter()
const notificationStore = useNotificationStore()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const pageSize = 10

const statusTabs = [
  { label: '全部', value: null },
  { label: '未读', value: 0 },
  { label: '已读', value: 1 }
]

const isRead = computed(() => {
  const raw = route.query.isRead
  return raw === undefined || raw === '' ? null : Number(raw)
})

const page = computed(() => Number(route.query.page) || 1)

const unreadCount = computed(() => notificationStore.unreadCount)

function updateQuery(patch) {
  const query = { ...route.query, ...patch }
  Object.keys(query).forEach((key) => {
    if (query[key] === undefined || query[key] === null || query[key] === '') {
      delete query[key]
    }
  })
  router.replace({ query })
}

function changeStatus(value) {
  if (isRead.value === value) return
  updateQuery({ isRead: value ?? undefined, page: 1 })
}

function handlePageChange(current) {
  updateQuery({ page: current })
}

async function fetchNotifications() {
  loading.value = true
  try {
    const data = await getNotifications({
      isRead: isRead.value,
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

async function fetchUnread() {
  await notificationStore.fetchUnreadCount()
}

watch(
  () => route.query,
  () => {
    fetchNotifications()
    fetchUnread()
  },
  { immediate: true }
)

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

async function handleRead(msg) {
  try {
    await markNotificationRead(msg.id)
    msg.isRead = 1
    notificationStore.unreadCount = Math.max(notificationStore.unreadCount - 1, 0)
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handleOpen(msg) {
  if (msg.isRead === 0) {
    await handleRead(msg)
  }
  if (msg.bizType === 'SHIPMENT' && msg.bizId) {
    router.push(`/orders/${msg.bizId}/logistics`)
    return
  }
  if (msg.bizType === 'ORDER' && msg.bizId) {
    router.push(`/orders/${msg.bizId}`)
    return
  }
  if (msg.bizType === 'SYSTEM') {
    router.push('/apply-shop')
  }
}

async function handleMarkAll() {
  if (!unreadCount.value) return
  try {
    await markAllNotificationsRead()
    ElMessage.success('已全部标记已读')
    await fetchNotifications()
    await fetchUnread()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handleDelete(msg) {
  try {
    await ElMessageBox.confirm('确定删除这条消息吗？', '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await deleteNotification(msg.id)
    ElMessage.success('已删除')
    list.value = list.value.filter((item) => item.id !== msg.id)
    total.value = Math.max(total.value - 1, 0)
    await fetchUnread()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}
</script>

<template>
  <div class="message-page">
    <header class="page-head">
      <div class="head-left">
        <h1>消息中心</h1>
        <p class="page-subtitle">
          {{ unreadCount ? `未读 ${unreadCount} 条消息` : '订单、物流与优惠通知' }}
        </p>
      </div>
      <button
        type="button"
        class="mark-all"
        :disabled="!unreadCount"
        @click="handleMarkAll"
      >
        全部已读
      </button>
    </header>

    <div class="segmented" role="tablist" aria-label="消息状态">
      <button
        v-for="tab in statusTabs"
        :key="tab.label"
        type="button"
        role="tab"
        class="segment"
        :aria-selected="isRead === tab.value"
        :class="{ active: isRead === tab.value }"
        @click="changeStatus(tab.value)"
      >
        {{ tab.label }}
      </button>
    </div>

    <div v-if="loading" class="loading-wrap">
      <div v-for="n in 3" :key="n" class="panel msg-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-line w60" />
      </div>
    </div>

    <div v-else-if="list.length" class="msg-list">
      <article
        v-for="(msg, index) in list"
        :key="msg.id"
        class="panel msg-card"
        :class="{ unread: msg.isRead === 0 }"
        :style="{ animationDelay: `${index * 30}ms` }"
      >
        <div class="msg-main" @click="handleOpen(msg)">
          <div class="msg-top">
            <span class="type-tag" :class="`type-${msg.type}`">{{ msg.typeText }}</span>
            <span class="msg-title">{{ msg.title }}</span>
            <span v-if="msg.isRead === 0" class="unread-dot" aria-label="未读" />
            <span class="msg-time">{{ formatDate(msg.createdAt) }}</span>
          </div>
          <p class="msg-content">{{ msg.content }}</p>
        </div>
        <div class="msg-actions">
          <button
            v-if="msg.isRead === 0"
            type="button"
            class="action-btn"
            @click.stop="handleRead(msg)"
          >
            标为已读
          </button>
          <button type="button" class="action-btn danger" @click.stop="handleDelete(msg)">
            删除
          </button>
        </div>
      </article>

      <div class="pager">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :page-size="pageSize"
          :current-page="page"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <div v-else class="panel empty-panel">
      <el-empty :description="isRead === null ? '暂无消息' : '该状态下暂无消息'" />
    </div>
  </div>
</template>

<style scoped>
.message-page {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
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

.mark-all {
  height: 36px;
  padding: 0 16px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-bg);
  color: var(--color-label);
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out);
}

.mark-all:hover:not(:disabled) {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.mark-all:disabled {
  color: var(--color-label-tertiary);
  cursor: not-allowed;
}

.segmented {
  display: inline-flex;
  gap: 3px;
  margin-top: var(--space-4);
  padding: 3px;
  border-radius: 10px;
  background: #e3e3e8;
}

.segment {
  height: 32px;
  padding: 0 16px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 14px;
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

.loading-wrap,
.msg-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.msg-card {
  padding: var(--space-4) var(--space-5);
  animation: rise var(--motion-base) var(--ease-out) backwards;
  transition: box-shadow var(--motion-fast) var(--ease-out);
}

.msg-card:hover {
  box-shadow: 0 8px 20px rgba(0, 0, 0, 0.06);
}

.msg-card.unread {
  box-shadow: inset 3px 0 0 var(--color-brand);
}

.msg-main {
  cursor: pointer;
}

.msg-top {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
}

.type-tag {
  padding: 1px 8px;
  border-radius: 6px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 11px;
  font-weight: 600;
}

.type-1 {
  background: rgba(0, 122, 255, 0.12);
  color: #0062cc;
}

.type-2 {
  background: rgba(52, 199, 89, 0.14);
  color: #1f9d63;
}

.type-3 {
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
}

.msg-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.unread-dot {
  width: 8px;
  height: 8px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--color-brand);
}

.msg-time {
  margin-left: auto;
  font-size: 12px;
  color: var(--color-label-tertiary);
  font-variant-numeric: tabular-nums;
}

.msg-content {
  margin: 8px 0 0;
  font-size: 14px;
  line-height: 1.6;
  color: var(--color-label-secondary);
}

.msg-actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-2);
  margin-top: var(--space-3);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-separator);
}

.action-btn {
  height: 32px;
  padding: 0 14px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-bg);
  color: var(--color-label);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out);
}

.action-btn:hover {
  background: #e9e9ee;
}

.action-btn.danger {
  background: transparent;
  color: var(--color-brand);
}

.action-btn.danger:hover {
  background: var(--color-brand-tint);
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

  .msg-card {
    padding: var(--space-3) var(--space-4);
  }

  .msg-time {
    width: 100%;
    margin-left: 0;
  }
}
</style>
