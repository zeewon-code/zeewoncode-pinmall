<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getCoupons, createCoupon, getCouponRecords } from '@/api/admin/coupon'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)

const dialogVisible = ref(false)
const formRef = ref()
const saving = ref(false)
const form = reactive({
  type: 1,
  title: '',
  conditionAmount: null,
  discountAmount: null,
  discountRate: null,
  validRange: [],
  total: 100
})

const rules = {
  title: [{ required: true, message: '请输入券名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择券类型', trigger: 'change' }],
  conditionAmount: [{ required: true, message: '请输入使用门槛金额', trigger: 'blur' }],
  discountAmount: [{ required: true, message: '请输入优惠金额', trigger: 'blur' }],
  discountRate: [{ required: true, message: '请输入折扣', trigger: 'blur' }],
  validRange: [{ required: true, message: '请选择有效期', trigger: 'change' }],
  total: [{ required: true, message: '请输入发放总数', trigger: 'blur' }]
}

const recordsVisible = ref(false)
const recordsLoading = ref(false)
const records = ref([])
const recordsTotal = ref(0)
const recordsPage = ref(1)
const recordsSize = ref(10)
const currentCoupon = ref(null)

const typeText = { 1: '满减券', 2: '折扣券' }

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function couponValue(row) {
  if (row.type === 2) {
    const rate = Number(row.discountRate)
    return Number.isFinite(rate) ? `${(rate * 10).toFixed(1)} 折` : '-'
  }
  return `减 ¥${row.discountAmount}`
}

function couponCondition(row) {
  const amount = Number(row.conditionAmount)
  return amount > 0 ? `满 ¥${row.conditionAmount} 可用` : '无门槛'
}

function isExpired(row) {
  if (!row.validTo) return false
  return new Date(row.validTo).getTime() < Date.now()
}

const recordStatusText = { 0: '未使用', 1: '已使用', 2: '已过期' }

async function fetchList() {
  loading.value = true
  try {
    const data = await getCoupons({ page: page.value, size: size.value })
    list.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

function resetForm() {
  const now = new Date()
  const end = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000)
  const pad = (num) => String(num).padStart(2, '0')
  const fmt = (date) =>
    `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(
      date.getHours()
    )}:${pad(date.getMinutes())}:00`
  Object.assign(form, {
    type: 1,
    title: '',
    conditionAmount: null,
    discountAmount: null,
    discountRate: null,
    validRange: [fmt(now), fmt(end)],
    total: 100
  })
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const payload = {
    title: form.title.trim(),
    type: form.type,
    validFrom: form.validRange?.[0],
    validTo: form.validRange?.[1],
    total: Number(form.total)
  }
  if (form.type === 1) {
    payload.conditionAmount = Number(form.conditionAmount)
    payload.discountAmount = Number(form.discountAmount)
    if (!(payload.conditionAmount > payload.discountAmount)) {
      ElMessage.warning('使用门槛金额必须大于优惠金额')
      return
    }
  } else {
    payload.discountRate = Number(form.discountRate)
    if (!(payload.discountRate > 0 && payload.discountRate < 1)) {
      ElMessage.warning('折扣需在 0.1 ~ 0.99 之间（即 1~9.9 折）')
      return
    }
    if (Number(form.conditionAmount) > 0) {
      payload.conditionAmount = Number(form.conditionAmount)
    }
  }

  saving.value = true
  try {
    await createCoupon(payload)
    ElMessage.success('优惠券创建成功')
    dialogVisible.value = false
    page.value = 1
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function fetchRecords() {
  recordsLoading.value = true
  try {
    const data = await getCouponRecords(currentCoupon.value.id, {
      page: recordsPage.value,
      size: recordsSize.value
    })
    records.value = data?.records || []
    recordsTotal.value = data?.total || 0
  } catch (e) {
    records.value = []
    recordsTotal.value = 0
  } finally {
    recordsLoading.value = false
  }
}

function openRecords(row) {
  currentCoupon.value = row
  recordsPage.value = 1
  recordsVisible.value = true
  fetchRecords()
}

function handleRecordsPageChange(current) {
  recordsPage.value = current
  fetchRecords()
}

onMounted(fetchList)
</script>

<template>
  <div class="admin-coupons">
    <div class="page-head">
      <div class="head-left">
        <h1>优惠券管理</h1>
        <span v-if="total" class="head-count">共 {{ total }} 张券</span>
      </div>
      <el-button type="primary" @click="openCreate">创建优惠券</el-button>
    </div>

    <div class="panel table-panel">
      <el-table v-loading="loading" :data="list" style="width: 100%">
        <el-table-column label="券名称" min-width="200">
          <template #default="{ row }">
            <div class="coupon-cell">
              <span class="coupon-title">{{ row.title }}</span>
              <span class="coupon-type" :class="row.type === 2 ? 'discount' : 'reduce'">
                {{ typeText[row.type] || '未知' }}
              </span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="优惠" width="130">
          <template #default="{ row }">
            <span class="coupon-value">{{ couponValue(row) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="使用条件" width="150">
          <template #default="{ row }">{{ couponCondition(row) }}</template>
        </el-table-column>

        <el-table-column label="有效期至" width="150">
          <template #default="{ row }">
            <span :class="{ expired: isExpired(row) }">{{ formatDate(row.validTo) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="已领 / 总量" width="130">
          <template #default="{ row }">
            <span class="issued">{{ row.issued }} / {{ row.issued + row.remain }}</span>
          </template>
        </el-table-column>

        <el-table-column label="剩余" width="100">
          <template #default="{ row }">
            <span class="remain">{{ row.remain }}</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="110" align="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openRecords(row)">领取记录</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无优惠券" :image-size="70" />
        </template>
      </el-table>

      <div v-if="total > 0" class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="size"
          :current-page="page"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" title="创建优惠券" width="520px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="券类型" prop="type">
          <el-radio-group v-model="form.type">
            <el-radio :value="1">满减券</el-radio>
            <el-radio :value="2">折扣券</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="券名称" prop="title">
          <el-input v-model="form.title" maxlength="30" placeholder="如：新人专享满减券" />
        </el-form-item>

        <el-form-item label="使用门槛" prop="conditionAmount">
          <el-input v-model="form.conditionAmount" placeholder="满多少元可用，0 表示无门槛" />
        </el-form-item>

        <el-form-item v-if="form.type === 1" label="优惠金额" prop="discountAmount">
          <el-input v-model="form.discountAmount" placeholder="减免金额，需小于门槛金额" />
        </el-form-item>

        <el-form-item v-else label="折扣率" prop="discountRate">
          <el-input v-model="form.discountRate" placeholder="0.85 表示 8.5 折（范围 0.1~0.99）" />
        </el-form-item>

        <el-form-item label="有效期" prop="validRange">
          <el-date-picker
            v-model="form.validRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="生效时间"
            end-placeholder="失效时间"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="发放总数" prop="total">
          <el-input-number v-model="form.total" :min="1" :max="999999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="recordsVisible"
      :title="`领取记录 · ${currentCoupon?.title || ''}`"
      width="760px"
      append-to-body
    >
      <el-table v-loading="recordsLoading" :data="records" size="small">
        <el-table-column prop="userCouponId" label="记录编号" width="100" />
        <el-table-column prop="userId" label="用户编号" width="90" />
        <el-table-column prop="nickname" label="用户昵称" min-width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="record-tag" :class="`record-${row.status}`">
              {{ recordStatusText[row.status] || '未知' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="领取时间" min-width="150">
          <template #default="{ row }">{{ formatDate(row.receivedAt) }}</template>
        </el-table-column>
        <el-table-column label="使用时间" min-width="150">
          <template #default="{ row }">{{ formatDate(row.usedAt) || '-' }}</template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无领取记录" :image-size="60" />
        </template>
      </el-table>

      <div v-if="recordsTotal > 0" class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="recordsTotal"
          :page-size="recordsSize"
          :current-page="recordsPage"
          @current-change="handleRecordsPageChange"
        />
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.admin-coupons {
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

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.table-panel {
  padding: 10px 16px 16px;
}

.coupon-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.coupon-title {
  font-size: 14px;
  color: #333;
  font-weight: 500;
}

.coupon-type {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
}

.coupon-type.reduce {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.coupon-type.discount {
  background: #f4ecff;
  color: #7b3fe4;
}

.coupon-value {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-brand);
}

.issued {
  font-size: 13px;
  color: #555;
}

.remain {
  font-size: 13px;
  color: var(--color-success);
  font-weight: 500;
}

.expired {
  color: var(--color-label-tertiary);
}

.record-tag {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
}

.record-0 {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.record-1 {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.record-2 {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
