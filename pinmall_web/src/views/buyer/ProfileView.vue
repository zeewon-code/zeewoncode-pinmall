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
    <div class="panel user-card">
      <div class="avatar">
        <img v-if="userStore.avatar" :src="userStore.avatar" alt="头像" />
        <span v-else>{{ avatarText }}</span>
      </div>
      <div class="user-info">
        <h1>{{ userStore.nickname || '买家' }}</h1>
        <p>买家账号</p>
      </div>
      <div class="user-actions">
        <button type="button" class="logout-btn" @click="openEditProfile">编辑资料</button>
        <button type="button" class="logout-btn" @click="handleLogout">退出登录</button>
      </div>
    </div>

    <div class="panel wallet-card">
      <div class="wallet-info">
        <span class="wallet-label">账户余额</span>
        <span v-loading="balanceLoading" class="wallet-value"><i>¥</i>{{ balanceText }}</span>
      </div>
      <div class="wallet-actions">
        <button type="button" class="wallet-btn ghost" @click="openLogsDialog">查看账单</button>
        <button type="button" class="wallet-btn" @click="openRechargeDialog">充值余额</button>
      </div>
    </div>

    <div class="panel section-card">
      <div class="section-head">我的服务</div>
      <div class="entry-grid">
        <router-link
          v-for="entry in entries"
          :key="entry.to"
          :to="entry.to"
          class="entry-item"
        >
          <div class="entry-main">
            <span class="entry-title">
              {{ entry.title }}
              <span v-if="entry.badge" class="entry-badge">
                {{ entry.badge > 99 ? '99+' : entry.badge }}
              </span>
            </span>
            <span class="entry-desc">{{ entry.desc }}</span>
          </div>
          <span class="entry-arrow">›</span>
        </router-link>
      </div>
    </div>

    <router-link to="/products" class="panel shop-entry">
      继续逛逛商品 →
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
  max-width: 820px;
  margin: 0 auto;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.user-card {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 26px 28px;
  margin-bottom: 16px;
  background: linear-gradient(120deg, #fff6f3, #ffffff 60%);
}

.avatar {
  width: 64px;
  height: 64px;
  flex-shrink: 0;
  border-radius: 50%;
  background: linear-gradient(135deg, #ffb199, #e02e24);
  color: #fff;
  font-size: 26px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8px 18px rgba(224, 46, 36, 0.22);
}

.avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 50%;
}

.user-actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

.user-info {
  flex: 1;
  min-width: 0;
}

.user-info h1 {
  margin: 0;
  font-size: 22px;
  color: #222;
}

.user-info p {
  margin: 8px 0 0;
  font-size: 13px;
  color: #999;
}

.logout-btn {
  height: 34px;
  padding: 0 20px;
  border-radius: 999px;
  border: 1px solid #e8e8e8;
  background: #fff;
  color: #666;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.logout-btn:hover {
  border-color: #ffb3ab;
  color: #e02e24;
}

.wallet-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 20px 28px;
  margin-bottom: 16px;
  background: linear-gradient(120deg, #fffbf0, #ffffff 60%);
}

.wallet-info {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.wallet-label {
  font-size: 13px;
  color: #999;
}

.wallet-value {
  font-size: 30px;
  font-weight: 700;
  color: #e02e24;
  line-height: 1.1;
}

.wallet-value i {
  margin-right: 3px;
  font-style: normal;
  font-size: 15px;
}

.wallet-btn {
  height: 34px;
  padding: 0 20px;
  border-radius: 999px;
  border: 1px solid #ffd0c9;
  background: #fff;
  color: #e02e24;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.wallet-btn:hover {
  background: #fff1f0;
}

.wallet-actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

.wallet-btn.ghost {
  border-color: #e8e8e8;
  color: #666;
}

.wallet-btn.ghost:hover {
  border-color: #ffb3ab;
  color: #e02e24;
  background: #fff5f3;
}

.log-wrap {
  min-height: 160px;
}

.log-list {
  display: flex;
  flex-direction: column;
}

.log-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px dashed #f0f0f0;
}

.log-row:last-child {
  border-bottom: none;
}

.log-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.log-type {
  font-size: 14px;
  font-weight: 500;
  color: #333;
}

.log-remark {
  font-size: 12px;
  color: #999;
}

.log-time {
  font-size: 12px;
  color: #c0c4cc;
}

.log-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  flex-shrink: 0;
}

.log-amount {
  font-size: 16px;
  font-weight: 600;
}

.log-amount.income {
  color: #1f9d63;
}

.log-amount.expense {
  color: #e02e24;
}

.log-balance {
  font-size: 12px;
  color: #999;
}

.log-pager {
  display: flex;
  justify-content: center;
  margin-top: 12px;
}

.balance-tip {
  margin: 0 0 12px;
  font-size: 13px;
  color: #909399;
}

.section-card {
  padding: 22px 24px;
  margin-bottom: 16px;
}

.section-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  font-size: 16px;
  font-weight: 600;
  color: #222;
}

.section-head::before {
  content: '';
  width: 4px;
  height: 16px;
  border-radius: 2px;
  background: linear-gradient(180deg, #ff6a3d, #e02e24);
}

.entry-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.entry-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid #f2f2f2;
  background: #fcfcfd;
  transition: all 0.2s;
}

.entry-item:hover {
  border-color: #ffd0c9;
  background: #fff8f6;
  transform: translateY(-1px);
}

.entry-main {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.entry-title {
  font-size: 15px;
  font-weight: 600;
  color: #333;
  display: flex;
  align-items: center;
  gap: 8px;
}

.entry-badge {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: #e02e24;
  color: #fff;
  font-size: 11px;
  line-height: 18px;
  text-align: center;
  font-weight: 600;
}

.entry-desc {
  font-size: 12px;
  color: #999;
}

.entry-arrow {
  flex-shrink: 0;
  font-size: 20px;
  color: #c0c4cc;
}

.shop-entry {
  display: block;
  padding: 16px;
  text-align: center;
  font-size: 14px;
  color: #e02e24;
  transition: all 0.2s;
}

.shop-entry:hover {
  border-color: #ffd0c9;
  background: #fff8f6;
}

@media (max-width: 768px) {
  .user-card {
    padding: 20px;
  }

  .entry-grid {
    grid-template-columns: 1fr;
  }

  .logout-btn {
    padding: 0 14px;
  }
}
</style>
