<script setup>
import { computed, onMounted, ref } from 'vue'
import { getAdminDashboard, getRefundDashboard } from '@/api/admin/dashboard'

const loading = ref(false)
const refundLoading = ref(false)
const data = ref(null)
const refundData = ref(null)

const statusColors = {
  0: '#e02e24',
  1: '#d48806',
  2: '#2f6fed',
  3: '#1f9d63',
  4: '#909399',
  5: '#b6bac2'
}

const refundStatusColors = {
  0: '#d48806',
  1: '#2f6fed',
  2: '#1f9d63',
  3: '#e02e24',
  4: '#909399'
}

const cards = computed(() => [
  { label: '买家总数', value: data.value?.userCount ?? 0, unit: '人' },
  { label: '店铺总数', value: data.value?.merchantCount ?? 0, unit: '家' },
  { label: '商品总数', value: data.value?.spuCount ?? 0, unit: '件' },
  { label: '订单总数', value: data.value?.totalOrderCount ?? 0, unit: '笔' },
  { label: '今日订单', value: data.value?.todayOrderCount ?? 0, unit: '笔' },
  { label: '今日成交', value: data.value?.todayPaidOrderCount ?? 0, unit: '笔' }
])

const dist = computed(() => data.value?.orderStatusDist || [])

const maxCount = computed(() =>
  Math.max(1, ...dist.value.map((item) => Number(item.count) || 0))
)

const refundCards = computed(() => [
  { label: '累计退款单', value: refundData.value?.totalRefundCount ?? 0, unit: '笔' },
  { label: '累计退款金额', value: refundData.value?.totalRefundAmount ?? '0.00', unit: '元', money: true },
  { label: '待处理退款', value: refundData.value?.pendingRefundCount ?? 0, unit: '笔' },
  { label: '退货中', value: refundData.value?.returnInProgressCount ?? 0, unit: '笔' },
  { label: '退货完成', value: refundData.value?.returnCompletedCount ?? 0, unit: '笔' }
])

const refundTrend = computed(() => refundData.value?.trend || [])

const refundTrendMax = computed(() =>
  Math.max(1, ...refundTrend.value.map((item) => Number(item.count) || 0))
)

const refundDist = computed(() => refundData.value?.statusDist || [])

const refundDistMax = computed(() =>
  Math.max(1, ...refundDist.value.map((item) => Number(item.count) || 0))
)

const merchantRank = computed(() => refundData.value?.merchantRank || [])

async function fetchData() {
  loading.value = true
  try {
    data.value = await getAdminDashboard()
  } catch (e) {
    data.value = null
  } finally {
    loading.value = false
  }
}

async function fetchRefundData() {
  refundLoading.value = true
  try {
    refundData.value = await getRefundDashboard()
  } catch (e) {
    refundData.value = null
  } finally {
    refundLoading.value = false
  }
}

function refreshAll() {
  fetchData()
  fetchRefundData()
}

onMounted(refreshAll)
</script>

<template>
  <div class="admin-dashboard">
    <div class="page-head">
      <h1>平台看板</h1>
      <button type="button" class="refresh-btn" @click="refreshAll">刷新数据</button>
    </div>

    <div v-loading="loading">
      <div class="stat-grid">
        <div v-for="card in cards" :key="card.label" class="panel stat-card">
          <span class="stat-label">{{ card.label }}</span>
          <span class="stat-value">
            {{ card.value }}<i>{{ card.unit }}</i>
          </span>
        </div>
      </div>

      <div class="panel gmv-card">
        <div class="gmv-item">
          <span class="gmv-label">今日成交额（GMV）</span>
          <span class="gmv-value"><i>¥</i>{{ data?.todayGmv ?? '0.00' }}</span>
        </div>
        <div class="gmv-divider" />
        <div class="gmv-item">
          <span class="gmv-label">累计成交额（GMV）</span>
          <span class="gmv-value"><i>¥</i>{{ data?.totalGmv ?? '0.00' }}</span>
        </div>
      </div>

      <div class="panel dist-card">
        <div class="section-head">订单状态分布</div>
        <div v-if="dist.length" class="dist-list">
          <div v-for="item in dist" :key="item.status" class="dist-row">
            <span class="dist-name">{{ item.statusName }}</span>
            <div class="dist-bar">
              <div
                class="dist-fill"
                :style="{
                  width: `${(Number(item.count) / maxCount) * 100}%`,
                  background: statusColors[item.status] || '#909399'
                }"
              />
            </div>
            <span class="dist-count">{{ item.count }} 笔</span>
          </div>
        </div>
        <div v-else class="empty-tip">暂无订单数据</div>
      </div>

      <div class="section-title">退货退款运营</div>

      <div v-loading="refundLoading">
        <div class="refund-stat-grid">
          <div v-for="card in refundCards" :key="card.label" class="panel stat-card">
            <span class="stat-label">{{ card.label }}</span>
            <span class="stat-value" :class="{ 'money-value': card.money }">
              <template v-if="card.money"><i>¥</i>{{ card.value }}</template>
              <template v-else>{{ card.value }}<i>{{ card.unit }}</i></template>
            </span>
          </div>
        </div>

        <div class="refund-grid">
          <div class="panel trend-card">
            <div class="section-head">近 7 天退款趋势</div>
            <div v-if="refundTrend.length" class="trend-chart">
              <div
                v-for="item in refundTrend"
                :key="item.date"
                class="trend-col"
                :title="`${item.date}：${item.count} 笔 / ¥${item.amount}`"
              >
                <span class="trend-count">{{ item.count }}</span>
                <div class="trend-track">
                  <div
                    class="trend-fill"
                    :style="{ height: `${(Number(item.count) / refundTrendMax) * 100}%` }"
                  />
                </div>
                <span class="trend-date">{{ item.date }}</span>
              </div>
            </div>
            <div v-else class="empty-tip">暂无退款趋势数据</div>
          </div>

          <div class="panel dist-card">
            <div class="section-head">退款状态分布</div>
            <div v-if="refundDist.length" class="dist-list">
              <div v-for="item in refundDist" :key="item.status" class="dist-row">
                <span class="dist-name">{{ item.statusName }}</span>
                <div class="dist-bar">
                  <div
                    class="dist-fill"
                    :style="{
                      width: `${(Number(item.count) / refundDistMax) * 100}%`,
                      background: refundStatusColors[item.status] || '#909399'
                    }"
                  />
                </div>
                <span class="dist-count">{{ item.count }} 笔</span>
              </div>
            </div>
            <div v-else class="empty-tip">暂无退款数据</div>
          </div>
        </div>

        <div class="panel rank-card">
          <div class="section-head">商家退款排行 TOP5</div>
          <div v-if="merchantRank.length" class="rank-list">
            <div v-for="(item, index) in merchantRank" :key="item.merchantId" class="rank-row">
              <span class="rank-no" :class="`rank-${index + 1}`">{{ index + 1 }}</span>
              <span class="rank-shop">{{ item.shopName || `店铺 #${item.merchantId}` }}</span>
              <span class="rank-count">{{ item.refundCount }} 笔</span>
              <span class="rank-amount">¥{{ item.refundAmount }}</span>
            </div>
          </div>
          <div v-else class="empty-tip">暂无商家退款数据</div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.admin-dashboard {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.page-head h1 {
  margin: 0;
  font-size: 22px;
  color: #222;
}

.refresh-btn {
  height: 32px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid #dbe4f5;
  background: #fff;
  color: var(--color-info);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.refresh-btn:hover {
  background: var(--color-info-tint);
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.stat-card {
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.stat-label {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.stat-value {
  font-size: 28px;
  font-weight: 700;
  color: #222;
  line-height: 1.1;
}

.stat-value i {
  margin-left: 4px;
  font-style: normal;
  font-size: 13px;
  font-weight: 400;
  color: var(--color-label-secondary);
}

.gmv-card {
  display: flex;
  align-items: center;
  padding: 24px 28px;
  margin-bottom: 16px;
  background: linear-gradient(120deg, var(--color-info-tint), #ffffff 65%);
}

.gmv-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.gmv-label {
  font-size: 13px;
  color: #7b8794;
}

.gmv-value {
  font-size: 30px;
  font-weight: 700;
  color: var(--color-info);
}

.gmv-value i {
  font-style: normal;
  font-size: 15px;
  margin-right: 2px;
}

.gmv-divider {
  width: 1px;
  height: 48px;
  background: #e3eaf6;
  margin: 0 28px;
}

.dist-card {
  padding: 22px 24px;
}

.section-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 18px;
  font-size: 16px;
  font-weight: 600;
  color: #222;
}

.section-head::before {
  content: '';
  width: 4px;
  height: 16px;
  border-radius: 2px;
  background: linear-gradient(180deg, #5b9dff, var(--color-info));
}

.dist-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.dist-row {
  display: flex;
  align-items: center;
  gap: 14px;
}

.dist-name {
  width: 64px;
  flex-shrink: 0;
  font-size: 13px;
  color: #555;
}

.dist-bar {
  flex: 1;
  height: 12px;
  border-radius: 999px;
  background: var(--color-bg);
  overflow: hidden;
}

.dist-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.3s;
}

.dist-count {
  width: 62px;
  flex-shrink: 0;
  text-align: right;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.empty-tip {
  padding: 24px 0;
  text-align: center;
  color: var(--color-label-secondary);
  font-size: 13px;
}

.section-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 26px 0 14px;
  font-size: 18px;
  font-weight: 600;
  color: #222;
}

.section-title::before {
  content: '';
  width: 4px;
  height: 18px;
  border-radius: 2px;
  background: linear-gradient(180deg, #ff8a5b, var(--color-brand));
}

.refund-stat-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.money-value {
  font-size: 24px;
  color: var(--color-brand);
}

.money-value i {
  margin-right: 2px;
  font-size: 14px;
  color: var(--color-brand);
}

.refund-grid {
  display: grid;
  grid-template-columns: 1.2fr 1fr;
  gap: 14px;
  margin-bottom: 16px;
}

.trend-card {
  padding: 22px 24px;
}

.trend-chart {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
  height: 200px;
  padding-top: 10px;
}

.trend-col {
  flex: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.trend-count {
  font-size: 12px;
  color: #7b8794;
}

.trend-track {
  flex: 1;
  width: 100%;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.trend-fill {
  width: 60%;
  max-width: 34px;
  min-height: 4px;
  border-radius: 6px 6px 0 0;
  background: linear-gradient(180deg, #ff9a78, var(--color-brand));
  transition: height 0.3s;
}

.trend-date {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.rank-card {
  padding: 22px 24px;
}

.rank-list {
  display: flex;
  flex-direction: column;
}

.rank-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 11px 0;
  border-bottom: 1px dashed var(--color-separator);
  font-size: 13px;
}

.rank-row:last-child {
  border-bottom: none;
}

.rank-no {
  width: 22px;
  height: 22px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 6px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 12px;
  font-weight: 600;
}

.rank-1 {
  background: #fff1e8;
  color: #e8681f;
}

.rank-2 {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.rank-3 {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.rank-shop {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #333;
}

.rank-count {
  width: 70px;
  text-align: right;
  color: var(--color-label-secondary);
}

.rank-amount {
  width: 110px;
  text-align: right;
  color: var(--color-brand);
  font-weight: 600;
}

@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .refund-stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .refund-grid {
    grid-template-columns: 1fr;
  }

  .gmv-card {
    flex-direction: column;
    align-items: flex-start;
    gap: 16px;
  }

  .gmv-divider {
    width: 100%;
    height: 1px;
    margin: 0;
  }
}
</style>
