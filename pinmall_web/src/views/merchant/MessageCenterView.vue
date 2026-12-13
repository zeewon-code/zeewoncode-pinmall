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
  if (msg.bizType === 'ORDER') {
    const text = `${msg.title || ''}${msg.content || ''}`
    if (text.includes('退货') || text.includes('退款')) {
      router.push('/merchant/refunds')
    } else {
      router.push('/merchant/orders')
    }
    return
  }
  if (msg.bizType === 'SYSTEM') {
    router.push('/merchant/shop')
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
    <div class="page-head">
      <div class="head-left">
        <h1>消息通知</h1>
        <span v-if="unreadCount" class="head-count">未读 {{ unreadCount }} 条</span>
      </div>
      <button
        type="button"
        class="mark-all"
        :disabled="!unreadCount"
        @click="handleMarkAll"
      >
        全部已读
      </button>
    </div>

    <div class="status-tabs">
      <button
        v-for="tab in statusTabs"
        :key="tab.label"
        type="button"
        class="status-tab"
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
      <div
        v-for="msg in list"
        :key="msg.id"
        class="panel msg-card"
        :class="{ unread: msg.isRead === 0 }"
      >
        <div class="msg-main" @click="handleOpen(msg)">
          <div class="msg-top">
            <span class="type-tag" :class="`type-${msg.type}`">{{ msg.typeText }}</span>
            <span class="msg-title">{{ msg.title }}</span>
            <span v-if="msg.isRead === 0" class="unread-dot" />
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
      </div>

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
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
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
  color: var(--color-brand);
}

.mark-all {
  height: 32px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid #ffd0c9;
  background: #fff;
  color: var(--color-brand);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.mark-all:hover:not(:disabled) {
  background: var(--color-brand-tint);
}

.mark-all:disabled {
  border-color: #eee;
  color: var(--color-label-tertiary);
  cursor: not-allowed;
}

.status-tabs {
  display: flex;
  gap: 4px;
  padding: 8px 12px;
  margin-bottom: 16px;
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.status-tab {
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
  color: var(--color-brand);
  background: var(--color-brand-tint);
}

.status-tab.active {
  color: var(--color-brand);
  background: var(--color-brand-tint);
  font-weight: 600;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.msg-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.msg-card {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px 20px;
}

.msg-card.unread {
  border-color: #ffd9d2;
  background: var(--color-surface);
}

.msg-main {
  flex: 1;
  min-width: 0;
  cursor: pointer;
}

.msg-top {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.type-tag {
  flex-shrink: 0;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
}

.type-1 {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.type-2 {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.type-3 {
  background: var(--color-warning-tint);
  color: var(--color-warning);
}

.type-4 {
  background: #f4ecff;
  color: #7b3fe4;
}

.type-5 {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.msg-title {
  font-size: 15px;
  font-weight: 600;
  color: #333;
}

.unread-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--color-brand);
}

.msg-time {
  margin-left: auto;
  font-size: 12px;
  color: var(--color-label-secondary);
}

.msg-content {
  margin: 8px 0 0;
  font-size: 13px;
  line-height: 1.6;
  color: #666;
  word-break: break-all;
}

.msg-actions {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.action-btn {
  height: 28px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid var(--color-separator);
  background: #fff;
  color: #666;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.action-btn:hover {
  border-color: var(--color-brand-tint);
  color: var(--color-brand);
}

.action-btn.danger:hover {
  border-color: var(--color-brand-tint);
  color: var(--color-brand);
  background: var(--color-brand-tint);
}

.pager {
  margin-top: 8px;
  display: flex;
  justify-content: center;
}

.empty-panel {
  padding: 48px 0;
}

.loading-wrap {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.skeleton-card {
  padding: 20px;
}

.sk {
  background: linear-gradient(90deg, var(--color-bg) 25%, #e9ebef 37%, var(--color-bg) 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 14px;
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
  .msg-card {
    align-items: flex-start;
    flex-direction: column;
    padding: 14px;
  }

  .msg-actions {
    width: 100%;
    flex-direction: row;
    justify-content: flex-end;
  }

  .msg-time {
    margin-left: 0;
  }
}
</style>
