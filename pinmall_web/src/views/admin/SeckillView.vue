<script setup>
import { onMounted, ref } from 'vue'
import { getSeckillDashboard } from '@/api/admin/seckill'

const loading = ref(false)
const dashboard = ref({
  activityCount: 0,
  ongoingCount: 0,
  merchantCount: 0,
  skuCount: 0,
  totalStock: 0,
  soldCount: 0,
  successOrderCount: 0,
  paidAmount: 0,
  activities: []
})

const phaseText = {
  ONGOING: '进行中',
  NOT_STARTED: '未开始',
  ENDED: '已结束',
  DISABLED: '已停用'
}

const phaseClass = {
  ONGOING: 'success',
  NOT_STARTED: 'info',
  ENDED: 'ended',
  DISABLED: 'disabled'
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function formatMoney(value) {
  const number = Number(value)
  if (!Number.isFinite(number)) return '0.00'
  return number.toFixed(2)
}

function activityStock(row) {
  const skus = row.skus || []
  return skus.reduce(
    (acc, sku) => {
      acc.total += Number(sku.totalStock) || 0
      acc.sold += Number(sku.soldCount) || 0
      return acc
    },
    { sold: 0, total: 0 }
  )
}

async function fetchDashboard() {
  loading.value = true
  try {
    const data = await getSeckillDashboard()
    dashboard.value = data || {
      activityCount: 0,
      ongoingCount: 0,
      merchantCount: 0,
      skuCount: 0,
      totalStock: 0,
      soldCount: 0,
      successOrderCount: 0,
      paidAmount: 0,
      activities: []
    }
  } catch (e) {
    dashboard.value = {
      activityCount: 0,
      ongoingCount: 0,
      merchantCount: 0,
      skuCount: 0,
      totalStock: 0,
      soldCount: 0,
      successOrderCount: 0,
      paidAmount: 0,
      activities: []
    }
  } finally {
    loading.value = false
  }
}

onMounted(fetchDashboard)
</script>

<template>
  <div class="admin-seckill">
    <div class="page-head">
      <div class="head-left">
        <h1>秒杀数据看板</h1>
        <span class="head-count">只读视图 · 汇总全平台秒杀活动数据</span>
      </div>
      <el-button :loading="loading" @click="fetchDashboard">刷新数据</el-button>
    </div>

    <div v-loading="loading" class="stat-grid">
      <div class="stat-card">
        <span class="stat-label">活动总数</span>
        <span class="stat-value">{{ dashboard.activityCount }}</span>
        <span class="stat-sub">进行中 {{ dashboard.ongoingCount }} 场</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">参与商家</span>
        <span class="stat-value">{{ dashboard.merchantCount }}</span>
        <span class="stat-sub">已创建秒杀活动的店铺</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">秒杀商品</span>
        <span class="stat-value">{{ dashboard.skuCount }}</span>
        <span class="stat-sub">
          已售 {{ dashboard.soldCount }} / 总库存 {{ dashboard.totalStock }}
        </span>
      </div>
      <div class="stat-card">
        <span class="stat-label">成功订单</span>
        <span class="stat-value">{{ dashboard.successOrderCount }}</span>
        <span class="stat-sub">抢购成功生成的订单</span>
      </div>
      <div class="stat-card highlight">
        <span class="stat-label">已支付金额</span>
        <span class="stat-value">¥{{ formatMoney(dashboard.paidAmount) }}</span>
        <span class="stat-sub">已支付订单（待发货 / 待收货 / 已完成）</span>
      </div>
    </div>

    <div class="panel table-panel">
      <el-table
        v-loading="loading"
        :data="dashboard.activities"
        row-key="id"
        style="width: 100%"
      >
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="expand-wrap">
              <el-table :data="row.skus || []" size="small" class="sku-table">
                <el-table-column prop="seckillSkuId" label="秒杀商品编号" width="110" />
                <el-table-column prop="skuId" label="规格编号" width="90" />
                <el-table-column prop="title" label="商品" min-width="180" />
                <el-table-column prop="specs" label="规格" min-width="120" />
                <el-table-column label="原价" width="100">
                  <template #default="{ row: sku }">¥{{ sku.originalPrice }}</template>
                </el-table-column>
                <el-table-column label="秒杀价" width="100">
                  <template #default="{ row: sku }">
                    <span class="price">¥{{ sku.seckillPrice }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="剩余 / 总库存" width="130">
                  <template #default="{ row: sku }">
                    <span class="stock">{{ sku.stock }} / {{ sku.totalStock }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="已售" width="80">
                  <template #default="{ row: sku }">{{ sku.soldCount }}</template>
                </el-table-column>
                <el-table-column label="限购" width="70">
                  <template #default="{ row: sku }">{{ sku.perUserLimit }}</template>
                </el-table-column>
                <template #empty>
                  <el-empty description="暂无秒杀商品" :image-size="50" />
                </template>
              </el-table>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="id" label="编号" width="70" />

        <el-table-column label="活动名称" min-width="220">
          <template #default="{ row }">
            <div class="title-cell">
              <span class="activity-title">{{ row.title }}</span>
              <span class="phase-tag" :class="phaseClass[row.phase]">
                {{ phaseText[row.phase] || '未知' }}
              </span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="商家" min-width="160">
          <template #default="{ row }">
            <span class="merchant-name">{{ row.merchantName || '未知商家' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="活动时间" min-width="290">
          <template #default="{ row }">
            <span class="time-text">
              {{ formatDate(row.startTime) }} ~ {{ formatDate(row.endTime) }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="商品数" width="90">
          <template #default="{ row }">{{ row.skus?.length || 0 }}</template>
        </el-table-column>

        <el-table-column label="已售 / 总库存" width="130">
          <template #default="{ row }">
            <span class="stock">
              {{ activityStock(row).sold }} / {{ activityStock(row).total }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="成功订单" width="100">
          <template #default="{ row }">{{ row.successOrderCount || 0 }}</template>
        </el-table-column>

        <el-table-column label="已支付金额" width="130">
          <template #default="{ row }">
            <span class="price">¥{{ formatMoney(row.paidAmount) }}</span>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无秒杀活动数据" :image-size="70" />
        </template>
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.admin-seckill {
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
  color: #999;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 18px 20px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.stat-card.highlight {
  background: var(--color-brand-tint);
  border-color: #ffd9d2;
}

.stat-label {
  font-size: 12px;
  color: #999;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #222;
  line-height: 1.2;
}

.stat-card.highlight .stat-value {
  color: var(--color-brand);
}

.stat-sub {
  font-size: 11px;
  color: var(--color-label-secondary);
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.table-panel {
  padding: 10px 16px 16px;
}

.title-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.activity-title {
  font-size: 14px;
  font-weight: 500;
  color: #333;
}

.phase-tag {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
}

.phase-tag.success {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.phase-tag.info {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.phase-tag.ended,
.phase-tag.disabled {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.merchant-name {
  font-size: 13px;
  color: #555;
}

.time-text {
  font-size: 12px;
  color: #666;
}

.expand-wrap {
  padding: 6px 12px 12px 48px;
}

.sku-table {
  background: var(--color-bg);
  border-radius: 10px;
}

.price {
  color: var(--color-brand);
  font-weight: 600;
}

.stock {
  color: var(--color-success);
  font-weight: 500;
}

@media (max-width: 1200px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .stat-grid {
    grid-template-columns: 1fr;
  }
}
</style>
