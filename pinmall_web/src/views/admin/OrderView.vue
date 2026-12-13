<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { getAdminOrders, getAdminRefunds } from '@/api/admin/order'
import { getMerchants } from '@/api/admin/merchant'

const activeTab = ref('orders')

const orderLoading = ref(false)
const orders = ref([])
const orderTotal = ref(0)
const orderPage = ref(1)
const orderSize = ref(10)
const orderQuery = reactive({ status: null, merchantId: null, timeRange: [] })

const refundLoading = ref(false)
const refunds = ref([])
const refundTotal = ref(0)
const refundPage = ref(1)
const refundSize = ref(10)
const refundQuery = reactive({ status: null })

const merchants = ref([])

const orderStatusTabs = [
  { label: '全部', value: null },
  { label: '待付款', value: 0 },
  { label: '待发货', value: 1 },
  { label: '待成团', value: 6 },
  { label: '待收货', value: 2 },
  { label: '已完成', value: 3 },
  { label: '已取消', value: 4 },
  { label: '已关闭', value: 5 }
]

const refundStatusTabs = [
  { label: '全部', value: null },
  { label: '待商家处理', value: 0 },
  { label: '退款中', value: 1 },
  { label: '退款成功', value: 2 },
  { label: '商家拒绝', value: 3 },
  { label: '用户撤销', value: 4 }
]

const reasonLabels = { 1: '不想要了', 2: '信息填错', 3: '商品缺货', 4: '其他' }

const statusTagClass = computed(() => (status) => `status-${status}`)

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

async function loadMerchants() {
  try {
    const data = await getMerchants({ page: 1, size: 100 })
    merchants.value = data?.records || []
  } catch (e) {
    merchants.value = []
  }
}

async function fetchOrders() {
  orderLoading.value = true
  try {
    const data = await getAdminOrders({
      status: orderQuery.status ?? undefined,
      merchantId: orderQuery.merchantId ?? undefined,
      startTime: orderQuery.timeRange?.[0] || undefined,
      endTime: orderQuery.timeRange?.[1] || undefined,
      page: orderPage.value,
      size: orderSize.value
    })
    orders.value = data?.records || []
    orderTotal.value = data?.total || 0
  } catch (e) {
    orders.value = []
    orderTotal.value = 0
  } finally {
    orderLoading.value = false
  }
}

async function fetchRefunds() {
  refundLoading.value = true
  try {
    const data = await getAdminRefunds({
      status: refundQuery.status ?? undefined,
      page: refundPage.value,
      size: refundSize.value
    })
    refunds.value = data?.records || []
    refundTotal.value = data?.total || 0
  } catch (e) {
    refunds.value = []
    refundTotal.value = 0
  } finally {
    refundLoading.value = false
  }
}

function changeOrderStatus(value) {
  if (orderQuery.status === value) return
  orderQuery.status = value
  orderPage.value = 1
  fetchOrders()
}

function changeRefundStatus(value) {
  if (refundQuery.status === value) return
  refundQuery.status = value
  refundPage.value = 1
  fetchRefunds()
}

function handleOrderFilterChange() {
  orderPage.value = 1
  fetchOrders()
}

function handleOrderPageChange(current) {
  orderPage.value = current
  fetchOrders()
}

function handleRefundPageChange(current) {
  refundPage.value = current
  fetchRefunds()
}

onMounted(() => {
  loadMerchants()
  fetchOrders()
  fetchRefunds()
})
</script>

<template>
  <div class="admin-orders">
    <div class="page-head">
      <h1>订单监管</h1>
    </div>

    <div class="tab-switch">
      <button
        type="button"
        class="switch-btn"
        :class="{ active: activeTab === 'orders' }"
        @click="activeTab = 'orders'"
      >
        全平台订单
      </button>
      <button
        type="button"
        class="switch-btn"
        :class="{ active: activeTab === 'refunds' }"
        @click="activeTab = 'refunds'"
      >
        全平台退款
      </button>
    </div>

    <template v-if="activeTab === 'orders'">
      <div class="toolbar panel">
        <el-select
          v-model="orderQuery.merchantId"
          class="filter-select"
          placeholder="全部店铺"
          clearable
          @change="handleOrderFilterChange"
        >
          <el-option
            v-for="shop in merchants"
            :key="shop.id"
            :label="shop.shopName"
            :value="shop.id"
          />
        </el-select>
        <el-date-picker
          v-model="orderQuery.timeRange"
          type="datetimerange"
          range-separator="至"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          value-format="YYYY-MM-DDTHH:mm:ss"
          @change="handleOrderFilterChange"
        />
        <div class="tabs">
          <button
            v-for="tab in orderStatusTabs"
            :key="tab.label"
            type="button"
            class="tab"
            :class="{ active: orderQuery.status === tab.value }"
            @click="changeOrderStatus(tab.value)"
          >
            {{ tab.label }}
          </button>
        </div>
      </div>

      <div class="panel table-panel">
        <el-table v-loading="orderLoading" :data="orders" style="width: 100%">
          <el-table-column label="订单号" min-width="180">
            <template #default="{ row }">
              <span class="order-no">{{ row.orderNo }}</span>
            </template>
          </el-table-column>

          <el-table-column label="商品" min-width="220">
            <template #default="{ row }">
              <div v-if="(row.items || []).length" class="item-list">
                <span v-for="item in row.items" :key="item.id" class="item-line">
                  {{ item.title }} × {{ item.quantity }}
                </span>
              </div>
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>

          <el-table-column label="金额" width="120">
            <template #default="{ row }">
              <span class="amount">¥{{ row.payableAmount }}</span>
            </template>
          </el-table-column>

          <el-table-column label="下单时间" width="150">
            <template #default="{ row }">{{ formatDate(row.createAt) }}</template>
          </el-table-column>

          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <span class="tag" :class="statusTagClass(row.status)">
                {{ row.statusText }}
              </span>
            </template>
          </el-table-column>

          <template #empty>
            <el-empty description="暂无订单" :image-size="70" />
          </template>
        </el-table>

        <div v-if="orderTotal > 0" class="pager">
          <el-pagination
            background
            layout="total, prev, pager, next"
            :total="orderTotal"
            :page-size="orderSize"
            :current-page="orderPage"
            @current-change="handleOrderPageChange"
          />
        </div>
      </div>
    </template>

    <template v-else>
      <div class="toolbar panel">
        <div class="tabs">
          <button
            v-for="tab in refundStatusTabs"
            :key="tab.label"
            type="button"
            class="tab"
            :class="{ active: refundQuery.status === tab.value }"
            @click="changeRefundStatus(tab.value)"
          >
            {{ tab.label }}
          </button>
        </div>
      </div>

      <div class="panel table-panel">
        <el-table v-loading="refundLoading" :data="refunds" style="width: 100%">
          <el-table-column label="退款单号" min-width="180">
            <template #default="{ row }">
              <span class="order-no">{{ row.refundNo }}</span>
            </template>
          </el-table-column>

          <el-table-column label="关联订单" min-width="180">
            <template #default="{ row }">
              <span class="order-no">{{ row.orderNo }}</span>
            </template>
          </el-table-column>

          <el-table-column label="退款金额" width="120">
            <template #default="{ row }">
              <span class="amount">¥{{ row.amount }}</span>
            </template>
          </el-table-column>

          <el-table-column label="退款原因" min-width="160">
            <template #default="{ row }">
              <span class="reason">
                {{ reasonLabels[row.reasonType] || '其他' }}
                <template v-if="row.reasonDesc"> · {{ row.reasonDesc }}</template>
              </span>
            </template>
          </el-table-column>

          <el-table-column label="申请时间" width="150">
            <template #default="{ row }">{{ formatDate(row.appliedAt) }}</template>
          </el-table-column>

          <el-table-column label="状态" width="120">
            <template #default="{ row }">
              <span class="tag" :class="`refund-${row.status}`">{{ row.statusText }}</span>
            </template>
          </el-table-column>

          <template #empty>
            <el-empty description="暂无退款" :image-size="70" />
          </template>
        </el-table>

        <div v-if="refundTotal > 0" class="pager">
          <el-pagination
            background
            layout="total, prev, pager, next"
            :total="refundTotal"
            :page-size="refundSize"
            :current-page="refundPage"
            @current-change="handleRefundPageChange"
          />
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.admin-orders {
  width: 100%;
}

.page-head {
  margin-bottom: 14px;
}

.page-head h1 {
  margin: 0;
  font-size: 22px;
  color: #222;
}

.tab-switch {
  display: inline-flex;
  gap: 4px;
  padding: 4px;
  margin-bottom: 16px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.switch-btn {
  padding: 8px 22px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: #666;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.switch-btn.active {
  background: var(--color-info-tint);
  color: var(--color-info);
  font-weight: 600;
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

.filter-select {
  width: 190px;
}

.tabs {
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
}

.tab {
  padding: 7px 14px;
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

.order-no {
  font-size: 13px;
  color: #555;
}

.item-list {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.item-line {
  font-size: 13px;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.muted {
  color: var(--color-label-tertiary);
  font-size: 13px;
}

.amount {
  font-weight: 600;
  color: var(--color-brand);
}

.reason {
  font-size: 13px;
  color: #666;
}

.tag {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
}

.status-0,
.refund-3 {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.status-1,
.refund-0 {
  background: var(--color-warning-tint);
  color: var(--color-warning);
}

.status-2 {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.status-3,
.refund-2 {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.status-4,
.status-5,
.refund-4 {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.refund-1 {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
