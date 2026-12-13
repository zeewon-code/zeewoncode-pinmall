<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { useNotificationStore } from '@/stores/notification'
import { getMyBalance, rechargeMyBalance, getMyBalanceLogs, updateMyProfile } from '@/api/user'
import ImageUploader from '@/components/ImageUploader.vue'

const router = useRouter()
const userStore = useUserStore()
const notificationStore = useNotificationStore()

const balance = ref(0)
const balanceLoading = ref(false)
const balanceDialogVisible = ref(false)
const balanceSaving = ref(false)
const balanceInput = ref(0)

const editVisible = ref(false)
const editSaving = ref(false)
const editForm = reactive({ nickName: '', avatar: '' })

const logsVisible = ref(false)
const logsLoading = ref(false)
const logs = ref([])
const logsTotal = ref(0)
const logPage = ref(1)
const logPageSize = 8

const avatarText = computed(() => (userStore.nickname || '买').slice(0, 1))
const balanceText = computed(() => Number(balance.value || 0).toFixed(2))

const entries = computed(() => [
  { title: '我的订单', desc: '查看全部订单与状态', to: '/orders' },
  { title: '待评价', desc: '评价已完成的订单', to: '/orders/unreviewed' },
  { title: '我的评价', desc: '查看已发表的评价记录', to: '/my-reviews' },
  { title: '申请开店', desc: '升级为商家，发布自己的商品', to: '/apply-shop' },
  { title: '退款/售后', desc: '退款申请与进度查询', to: '/orders/refunds' },
  { title: '收货地址', desc: '管理收货地址与默认地址', to: '/addresses' },
  { title: '领券中心', desc: '领取满减券与折扣券', to: '/coupons' },
  { title: '我的优惠券', desc: '查看未使用与已失效券', to: '/my-coupons' },
  { title: '我的拼团', desc: '拼团进度与邀请好友', to: '/groupons' },
  { title: '我的收藏', desc: '收藏的商品与降价提醒', to: '/favorites' },
  {
    title: '消息中心',
    desc: '订单、物流与优惠通知',
    to: '/messages',
    badge: notificationStore.unreadCount
  },
  { title: '购物车', desc: '查看已加入的商品', to: '/cart' }
])

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定退出登录吗？', '提示', { type: 'warning' })
    userStore.logout()
    router.replace('/login')
  } catch (e) {
    // 用户取消
  }
}

function openEditProfile() {
  editForm.nickName = userStore.nickname || ''
  editForm.avatar = userStore.avatar || ''
  editVisible.value = true
}

async function submitProfile() {
  const nickname = (editForm.nickName || '').trim()
  if (!nickname) {
    ElMessage.warning('请输入昵称')
    return
  }
  if (nickname.length > 10) {
    ElMessage.warning('昵称不能超过 10 个字符')
    return
  }
  if (/\s/.test(nickname)) {
    ElMessage.warning('昵称不能包含空白字符')
    return
  }
  editSaving.value = true
  try {
    await updateMyProfile({
      nickName: nickname,
      avatar: editForm.avatar || null
    })
    userStore.updateProfile({
      nickname,
      avatar: editForm.avatar || ''
    })
    ElMessage.success('个人资料已更新')
    editVisible.value = false
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    editSaving.value = false
  }
}

async function fetchBalance() {
  balanceLoading.value = true
  try {
    balance.value = await getMyBalance()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    balanceLoading.value = false
  }
}

function openRechargeDialog() {
  balanceInput.value = 100
  balanceDialogVisible.value = true
}

async function submitRecharge() {
  if (!balanceInput.value || Number(balanceInput.value) <= 0) {
    ElMessage.warning('充值金额必须大于 0')
    return
  }
  balanceSaving.value = true
  try {
    balance.value = await rechargeMyBalance(Number(balanceInput.value))
    ElMessage.success('充值成功')
    balanceDialogVisible.value = false
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    balanceSaving.value = false
  }
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

async function fetchLogs() {
  logsLoading.value = true
  try {
    const data = await getMyBalanceLogs({ page: logPage.value, size: logPageSize })
    logs.value = data?.records || []
    logsTotal.value = data?.total || 0
  } catch (e) {
    logs.value = []
    logsTotal.value = 0
  } finally {
    logsLoading.value = false
  }
}

function openLogsDialog() {
  logPage.value = 1
  logsVisible.value = true
  fetchLogs()
}

function handleLogPageChange(current) {
  logPage.value = current
  fetchLogs()
}

onMounted(fetchBalance)
</script>

<template>
  <div class="profile-page">
    <section class="panel profile-head">
      <div class="avatar">
        <img v-if="userStore.avatar" :src="userStore.avatar" alt="头像" />
        <span v-else>{{ avatarText }}</span>
      </div>
      <div class="user-info">
        <h1>{{ userStore.nickname || '买家' }}</h1>
        <p>买家账号</p>
      </div>
      <div class="user-actions">
        <button type="button" class="ghost-btn" @click="openEditProfile">编辑资料</button>
        <button type="button" class="ghost-btn" @click="handleLogout">退出登录</button>
      </div>
    </section>

    <section class="panel wallet-card">
      <div class="wallet-info">
        <span class="wallet-label">账户余额</span>
        <span v-loading="balanceLoading" class="wallet-value"><i>¥</i>{{ balanceText }}</span>
      </div>
      <div class="wallet-actions">
        <button type="button" class="ghost-btn" @click="openLogsDialog">查看账单</button>
        <button type="button" class="primary-btn" @click="openRechargeDialog">充值余额</button>
      </div>
    </section>

    <section class="panel section-card">
      <div class="section-head">我的服务</div>
      <div class="entry-list">
        <router-link
          v-for="entry in entries"
          :key="entry.to"
          :to="entry.to"
          class="entry-item"
        >
          <span class="entry-body">
            <span class="entry-title">
              {{ entry.title }}
              <span v-if="entry.badge" class="entry-badge">
                {{ entry.badge > 99 ? '99+' : entry.badge }}
              </span>
            </span>
            <span class="entry-desc">{{ entry.desc }}</span>
          </span>
          <span class="entry-arrow" aria-hidden="true">›</span>
        </router-link>
      </div>
    </section>

    <router-link to="/products" class="panel shop-entry">
      继续逛逛商品
      <span aria-hidden="true">›</span>
    </router-link>

    <el-dialog v-model="editVisible" title="编辑个人资料" width="420px" append-to-body>
      <el-form label-width="60px">
        <el-form-item label="头像">
          <ImageUploader v-model="editForm.avatar" scene="avatar" :limit="1" />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input
            v-model="editForm.nickName"
            maxlength="10"
            show-word-limit
            placeholder="请输入昵称"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="editSaving" @click="submitProfile">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="balanceDialogVisible" title="充值余额" width="420px" append-to-body>
      <p class="balance-tip">学习项目功能：输入充值金额，确认后立即到账。</p>
      <el-input-number
        v-model="balanceInput"
        :min="0.01"
        :max="999999.99"
        :precision="2"
        :step="100"
        controls-position="right"
        style="width: 100%"
      />
      <template #footer>
        <el-button @click="balanceDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="balanceSaving" @click="submitRecharge">
          确认充值
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="logsVisible" title="余额账单" width="560px" append-to-body>
      <div v-loading="logsLoading" class="log-wrap">
        <div v-if="logs.length" class="log-list">
          <div v-for="log in logs" :key="log.id" class="log-row">
            <div class="log-main">
              <span class="log-type">{{ log.typeText }}</span>
              <span class="log-remark">{{ log.remark }}</span>
              <span class="log-time">{{ formatDate(log.createdAt) }}</span>
            </div>
            <div class="log-right">
              <span
                class="log-amount"
                :class="Number(log.amount) >= 0 ? 'income' : 'expense'"
              >
                {{ Number(log.amount) >= 0 ? '+' : '' }}{{ Number(log.amount).toFixed(2) }}
              </span>
              <span class="log-balance">余额 ¥{{ Number(log.balanceAfter || 0).toFixed(2) }}</span>
            </div>
          </div>
        </div>
        <el-empty v-else description="暂无余额流水" :image-size="80" />
        <div v-if="logsTotal > logPageSize" class="log-pager">
          <el-pagination
            background
            layout="prev, pager, next"
            :total="logsTotal"
            :page-size="logPageSize"
            :current-page="logPage"
            @current-change="handleLogPageChange"
          />
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.profile-page {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.profile-head {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  flex-wrap: wrap;
  padding: var(--space-5);
}

.avatar {
  width: 72px;
  height: 72px;
  flex-shrink: 0;
  border-radius: 50%;
  overflow: hidden;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-size: 28px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.user-info h1 {
  margin: 0;
  font-size: 24px;
  line-height: 1.2;
  font-weight: 700;
  letter-spacing: -0.3px;
  color: var(--color-label);
}

.user-info p {
  margin: 4px 0 0;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.user-actions {
  display: flex;
  gap: var(--space-2);
  margin-left: auto;
}

.ghost-btn,
.primary-btn {
  height: 38px;
  padding: 0 16px;
  border: none;
  border-radius: var(--radius-pill);
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.ghost-btn {
  background: var(--color-bg);
  color: var(--color-label);
}

.ghost-btn:hover {
  background: #e9e9ee;
}

.primary-btn {
  background: var(--color-brand);
  color: #fff;
  font-weight: 600;
}

.primary-btn:hover {
  opacity: 0.9;
}

/* 余额卡片 */
.wallet-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
  padding: var(--space-5);
  background: linear-gradient(135deg, rgba(255, 59, 48, 0.08), rgba(255, 149, 0, 0.08));
}

.wallet-info {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.wallet-label {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.wallet-value {
  font-size: 34px;
  font-weight: 700;
  letter-spacing: -1px;
  color: var(--color-label);
  line-height: 1.1;
}

.wallet-value i {
  font-style: normal;
  font-size: 16px;
  margin-right: 3px;
  color: var(--color-label-secondary);
}

.wallet-actions {
  display: flex;
  gap: var(--space-2);
}

/* 服务列表 */
.section-card {
  padding: var(--space-4) var(--space-5);
}

.section-head {
  margin-bottom: var(--space-2);
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.2px;
  color: var(--color-label);
}

.entry-list {
  display: flex;
  flex-direction: column;
}

.entry-item {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  min-height: 56px;
  padding: 10px 0;
  border-bottom: 1px solid var(--color-separator);
  transition: opacity var(--motion-fast) var(--ease-out);
}

.entry-item:last-child {
  border-bottom: none;
}

.entry-item:hover {
  opacity: 0.65;
}

.entry-body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.entry-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 15px;
  font-weight: 500;
  color: var(--color-label);
}

.entry-badge {
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  color: #fff;
  font-size: 10px;
  font-weight: 600;
  line-height: 16px;
  text-align: center;
}

.entry-desc {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.entry-arrow {
  margin-left: auto;
  font-size: 20px;
  line-height: 1;
  color: var(--color-label-tertiary);
}

.shop-entry {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--space-4) var(--space-5);
  font-size: 15px;
  color: var(--color-brand);
}

/* 弹层 */
:deep(.el-dialog) {
  border-radius: 20px;
}

:deep(.el-dialog__title) {
  font-size: 17px;
  font-weight: 600;
}

:deep(.el-input__wrapper) {
  border-radius: 10px;
  background: var(--color-bg);
  box-shadow: none;
}

.balance-tip {
  margin: 0 0 var(--space-3);
  font-size: 13px;
  color: var(--color-label-secondary);
}

.log-wrap {
  min-height: 120px;
}

.log-list {
  display: flex;
  flex-direction: column;
}

.log-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-3) 0;
  border-bottom: 1px solid var(--color-separator);
}

.log-row:last-child {
  border-bottom: none;
}

.log-main {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.log-type {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
}

.log-remark {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.log-time {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.log-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
  flex-shrink: 0;
}

.log-amount {
  font-size: 15px;
  font-weight: 600;
}

.log-amount.income {
  color: #1f9d63;
}

.log-amount.expense {
  color: var(--color-brand);
}

.log-balance {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.log-pager {
  display: flex;
  justify-content: center;
  margin-top: var(--space-3);
}

.log-pager :deep(.el-pager li),
.log-pager :deep(.btn-prev),
.log-pager :deep(.btn-next) {
  border-radius: 8px;
}

@media (max-width: 768px) {
  .profile-head {
    padding: var(--space-4);
  }

  .avatar {
    width: 60px;
    height: 60px;
    font-size: 24px;
  }

  .user-info h1 {
    font-size: 20px;
  }

  .user-actions {
    width: 100%;
    margin-left: 0;
  }

  .user-actions .ghost-btn {
    flex: 1;
  }

  .wallet-card {
    padding: var(--space-4);
  }

  .wallet-value {
    font-size: 28px;
  }

  .wallet-actions {
    width: 100%;
  }

  .wallet-actions .ghost-btn,
  .wallet-actions .primary-btn {
    flex: 1;
  }

  .section-card {
    padding: var(--space-3) var(--space-4);
  }
}
</style>
