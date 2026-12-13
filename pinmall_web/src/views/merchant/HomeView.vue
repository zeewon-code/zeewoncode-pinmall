<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getMerchantDashboard, getMyShop } from '@/api/merchant/merchant'

const router = useRouter()

const loading = ref(false)
const dashboard = ref(null)
const shop = ref(null)

const stats = computed(() => [
  {
    label: '今日销售额',
    value: `¥${dashboard.value?.todaySales ?? '0.00'}`,
    tone: 'red'
  },
  {
    label: '今日订单',
    value: dashboard.value?.todayOrderCount ?? 0,
    tone: 'orange'
  },
  {
    label: '待发货订单',
    value: dashboard.value?.pendingShipCount ?? 0,
    tone: 'blue'
  },
  {
    label: '累计销售额',
    value: `¥${dashboard.value?.totalSales ?? '0.00'}`,
    tone: 'green'
  }
])

const lowStockSkus = computed(() => dashboard.value?.lowStockSkus || [])
const totalOrderCount = computed(() => dashboard.value?.totalOrderCount ?? 0)
const pendingShipCount = computed(() => dashboard.value?.pendingShipCount ?? 0)

function formatSpecs(specs) {
  if (!specs) return '默认规格'
  try {
    const parsed = JSON.parse(specs)
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      return Object.entries(parsed)
        .map(([key, value]) => `${key}: ${value}`)
        .join(' / ')
    }
  } catch (e) {
    // 非 JSON 时原样展示
  }
  return specs
}

function goPendingOrders() {
  router.push({ path: '/merchant/orders', query: { status: 1 } })
}

async function loadData() {
  loading.value = true
  try {
    const [dashboardData, shopData] = await Promise.all([
      getMerchantDashboard().catch(() => null),
      getMyShop().catch(() => null)
    ])
    dashboard.value = dashboardData
    shop.value = shopData
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<template>
  <div class="merchant-home">
    <div class="page-head">
      <div class="head-left">
        <h1>工作台</h1>
        <span v-if="shop?.shopName" class="shop-name">{{ shop.shopName }}</span>
        <span
          v-if="shop"
          class="shop-status"
          :class="{ on: shop.status === 1 }"
        >
          {{ shop.status === 1 ? '营业中' : '已打烊' }}
        </span>
      </div>
      <button type="button" class="primary-link" @click="goPendingOrders">
        处理待发货订单 →
      </button>
    </div>

    <div v-if="loading" class="stat-grid">
      <div v-for="n in 4" :key="n" class="stat-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-value" />
      </div>
    </div>

    <template v-else>
      <div class="stat-grid">
        <div v-for="item in stats" :key="item.label" class="stat-card" :class="item.tone">
          <span class="stat-label">{{ item.label }}</span>
          <span class="stat-value">{{ item.value }}</span>
        </div>
      </div>

      <div class="content-grid">
        <div class="panel todo-panel">
          <div class="panel-head">今日待办</div>
          <button type="button" class="todo-row" @click="goPendingOrders">
            <span class="todo-dot red" />
            <span class="todo-text">待发货订单</span>
            <span class="todo-count">{{ pendingShipCount }}</span>
            <span class="todo-arrow">去发货 →</span>
          </button>
          <div class="todo-row">
            <span class="todo-dot orange" />
            <span class="todo-text">低库存规格</span>
            <span class="todo-count">{{ lowStockSkus.length }}</span>
            <span class="todo-hint">库存 ≤ 10</span>
          </div>
          <div class="todo-row">
            <span class="todo-dot blue" />
            <span class="todo-text">累计订单</span>
            <span class="todo-count">{{ totalOrderCount }}</span>
            <span class="todo-hint">全部状态</span>
          </div>
        </div>

        <div class="panel welcome-panel">
          <div class="welcome-title">欢迎回来，{{ shop?.shopName || '商家' }}</div>
          <p class="welcome-desc">
            在这里可以处理订单发货、维护店铺信息。商品管理与退款审核将在后续版本开放。
          </p>
          <div class="welcome-actions">
            <button type="button" class="btn primary" @click="goPendingOrders">
              去处理订单
            </button>
            <button type="button" class="btn ghost" @click="router.push('/merchant/shop')">
              店铺设置
            </button>
          </div>
        </div>
      </div>

      <div class="panel stock-panel">
        <div class="panel-head">
          低库存提醒
          <span class="head-sub">库存 ≤ 10 的在售规格</span>
        </div>

        <div v-if="lowStockSkus.length" class="stock-table">
          <div class="stock-row stock-header">
            <span>商品</span>
            <span>规格</span>
            <span>剩余库存</span>
          </div>
          <div v-for="sku in lowStockSkus" :key="sku.skuId" class="stock-row">
            <span class="stock-title">{{ sku.title }}</span>
            <span class="stock-specs">{{ formatSpecs(sku.specs) }}</span>
            <span class="stock-count">{{ sku.stock }}</span>
          </div>
        </div>
        <el-empty v-else description="暂无低库存商品" :image-size="60" />
      </div>
    </template>
  </div>
</template>

<style scoped>
.merchant-home {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.head-left {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
}

.page-head h1 {
  margin: 0;
  font-size: 22px;
  color: #222;
}

.shop-name {
  font-size: 13px;
  color: #777;
}

.shop-status {
  padding: 2px 9px;
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 11px;
}

.shop-status.on {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.primary-link {
  border: none;
  background: none;
  padding: 0;
  color: var(--color-brand);
  font-size: 13px;
  cursor: pointer;
}

.primary-link:hover {
  text-decoration: underline;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  position: relative;
  padding: 20px 22px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow: hidden;
}

.stat-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 18px;
  bottom: 18px;
  width: 4px;
  border-radius: 0 4px 4px 0;
}

.stat-card.red::before {
  background: linear-gradient(180deg, var(--color-brand), var(--color-brand));
}

.stat-card.orange::before {
  background: linear-gradient(180deg, #ffc069, #fa8c16);
}

.stat-card.blue::before {
  background: linear-gradient(180deg, #6ea8ff, var(--color-info));
}

.stat-card.green::before {
  background: linear-gradient(180deg, #5fd79c, var(--color-success));
}

.stat-label {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #222;
  line-height: 1.1;
  word-break: break-all;
}

.stat-card.red .stat-value,
.stat-card.green .stat-value {
  color: var(--color-brand);
}

.stat-card.green .stat-value {
  color: var(--color-success);
}

.content-grid {
  display: grid;
  grid-template-columns: 1.1fr 1fr;
  gap: 16px;
  margin-bottom: 16px;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
  padding: 20px 22px;
}

.panel-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 14px;
  font-size: 16px;
  font-weight: 600;
  color: #222;
}

.head-sub {
  font-size: 12px;
  font-weight: 400;
  color: var(--color-label-secondary);
}

.todo-row {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 12px 4px;
  border: none;
  border-top: 1px dashed var(--color-separator);
  background: none;
  text-align: left;
  font-size: 13px;
  color: #555;
  cursor: default;
}

button.todo-row {
  cursor: pointer;
}

button.todo-row:hover .todo-text {
  color: var(--color-brand);
}

.todo-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex-shrink: 0;
}

.todo-dot.red {
  background: var(--color-brand);
}

.todo-dot.orange {
  background: #fa8c16;
}

.todo-dot.blue {
  background: var(--color-info);
}

.todo-text {
  flex: 1;
  transition: color 0.2s;
}

.todo-count {
  font-size: 16px;
  font-weight: 600;
  color: #222;
}

.todo-arrow,
.todo-hint {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.welcome-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  background: linear-gradient(135deg, #fff7f5, #fff);
}

.welcome-title {
  font-size: 18px;
  font-weight: 600;
  color: #222;
}

.welcome-desc {
  margin: 10px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--color-label-secondary);
}

.welcome-actions {
  margin-top: 18px;
  display: flex;
  gap: 10px;
}

.btn {
  height: 34px;
  padding: 0 18px;
  border-radius: 999px;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.btn.primary {
  border: none;
  background: linear-gradient(135deg, var(--color-brand), var(--color-brand));
  color: #fff;
  font-weight: 500;
  box-shadow: 0 6px 14px rgba(224, 46, 36, 0.22);
}

.btn.primary:hover {
  transform: translateY(-1px);
}

.btn.ghost {
  border: 1px solid #ffd0c9;
  background: #fff;
  color: var(--color-brand);
}

.btn.ghost:hover {
  background: var(--color-brand-tint);
}

.stock-table {
  border-top: 1px solid #f7f7f7;
}

.stock-row {
  display: grid;
  grid-template-columns: 1.6fr 1.4fr 100px;
  gap: 12px;
  align-items: center;
  padding: 11px 4px;
  border-bottom: 1px solid #f7f7f7;
  font-size: 13px;
  color: #555;
}

.stock-header {
  font-size: 12px;
  color: var(--color-label-secondary);
  border-bottom: 1px dashed var(--color-separator);
}

.stock-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.stock-specs {
  color: var(--color-label-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.stock-count {
  color: var(--color-brand);
  font-weight: 600;
}

.sk {
  background: linear-gradient(90deg, var(--color-bg) 25%, #e9ebef 37%, var(--color-bg) 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 12px;
  border-radius: 6px;
}

.sk-value {
  height: 26px;
  width: 60%;
  border-radius: 8px;
}

.w40 {
  width: 40%;
}

@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

@media (max-width: 1000px) {
  .stat-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .content-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 600px) {
  .stat-grid {
    grid-template-columns: 1fr;
  }
}
</style>
