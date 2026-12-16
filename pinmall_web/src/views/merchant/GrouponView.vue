<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMerchantGroupons,
  createGroupon,
  updateGrouponStatus
} from '@/api/merchant/groupon'
import { getMerchantSpus, getMerchantSpuDetail } from '@/api/merchant/spu'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref(null)

const statusTabs = [
  { label: '全部', value: null },
  { label: '启用中', value: 1 },
  { label: '已停用', value: 0 }
]

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const spuLoading = ref(false)
const skuLoading = ref(false)
const spus = ref([])
const skus = ref([])

const form = reactive({
  spuId: null,
  skuId: null,
  groupPrice: null,
  targetCount: 2,
  expireHours: 24,
  timeRange: []
})

const formRules = {
  spuId: [{ required: true, message: '请选择商品', trigger: 'change' }],
  skuId: [{ required: true, message: '请选择商品规格', trigger: 'change' }],
  groupPrice: [
    { required: true, message: '请输入拼团价', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (!(Number(value) > 0)) return callback(new Error('拼团价必须大于 0'))
        if (!/^\d+(\.\d{1,2})?$/.test(String(value))) {
          return callback(new Error('金额最多两位小数'))
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  targetCount: [{ required: true, message: '请输入成团人数', trigger: 'blur' }],
  expireHours: [{ required: true, message: '请输入成团期限', trigger: 'blur' }],
  timeRange: [{ required: true, message: '请选择活动时间', trigger: 'change' }]
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function formatDateTime(date) {
  const pad = (num) => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(
    date.getHours()
  )}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getMerchantGroupons({
      status: status.value ?? undefined,
      page: page.value,
      size: size.value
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

function changeStatus(value) {
  if (status.value === value) return
  status.value = value
  page.value = 1
  fetchList()
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

async function toggleStatus(row) {
  const target = row.status === 1 ? 0 : 1
  if (target === 0) {
    try {
      await ElMessageBox.confirm(
        '停用后该拼团进行中的团将失败，团内订单会自动取消并将已支付金额原路退回买家账户余额，确定停用吗？',
        '提示',
        { type: 'warning' }
      )
    } catch (e) {
      return
    }
  }
  try {
    await updateGrouponStatus(row.id, target)
    ElMessage.success(target === 1 ? '拼团活动已启用' : '拼团活动已停用')
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function loadSpus() {
  if (spus.value.length) return
  spuLoading.value = true
  try {
    const data = await getMerchantSpus({ page: 1, size: 100 })
    spus.value = data?.records || []
  } catch (e) {
    spus.value = []
  } finally {
    spuLoading.value = false
  }
}

async function handleSpuChange(spuId) {
  form.skuId = null
  skus.value = []
  if (!spuId) return
  skuLoading.value = true
  try {
    const detail = await getMerchantSpuDetail(spuId)
    skus.value = (detail?.skus || []).filter((sku) => sku.status === 1)
  } catch (e) {
    skus.value = []
  } finally {
    skuLoading.value = false
  }
}

function resetForm() {
  const start = new Date()
  const end = new Date(Date.now() + 48 * 60 * 60 * 1000)
  Object.assign(form, {
    spuId: null,
    skuId: null,
    groupPrice: null,
    targetCount: 2,
    expireHours: 24,
    timeRange: [formatDateTime(start), formatDateTime(end)]
  })
  skus.value = []
}

async function openCreate() {
  resetForm()
  loadSpus()
  dialogVisible.value = true
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  const target = Number(form.targetCount)
  if (!Number.isInteger(target) || target < 2) {
    ElMessage.warning('成团人数至少为 2')
    return
  }
  const expire = Number(form.expireHours)
  if (!Number.isInteger(expire) || expire < 4 || expire > 24) {
    ElMessage.warning('成团期限需在 4~24 小时之间')
    return
  }
  if (!form.timeRange || form.timeRange.length !== 2) {
    ElMessage.warning('请选择活动时间')
    return
  }
  const start = new Date(form.timeRange[0])
  const end = new Date(form.timeRange[1])
  if (!(start < end)) {
    ElMessage.warning('活动结束时间必须晚于开始时间')
    return
  }
  if (!(end > new Date())) {
    ElMessage.warning('活动结束时间必须晚于当前时间')
    return
  }
  const minEnd = new Date(start.getTime() + expire * 60 * 60 * 1000)
  if (!(end > minEnd)) {
    ElMessage.warning(`活动结束时间必须晚于开始时间 + ${expire} 小时`)
    return
  }

  saving.value = true
  try {
    await createGroupon({
      skuId: form.skuId,
      groupPrice: Number(form.groupPrice),
      targetCount: target,
      expireHours: expire,
      startTime: form.timeRange[0],
      endTime: form.timeRange[1]
    })
    ElMessage.success('拼团活动创建成功')
    dialogVisible.value = false
    page.value = 1
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="merchant-groupons">
    <div class="page-head">
      <div class="head-left">
        <h1>拼团管理</h1>
        <span v-if="total" class="head-count">共 {{ total }} 个活动</span>
      </div>
      <el-button type="primary" @click="openCreate">创建拼团</el-button>
    </div>

    <div class="toolbar panel">
      <div class="tabs">
        <button
          v-for="tab in statusTabs"
          :key="tab.label"
          type="button"
          class="tab"
          :class="{ active: status === tab.value }"
          @click="changeStatus(tab.value)"
        >
          {{ tab.label }}
        </button>
      </div>
    </div>

    <div class="panel table-panel">
      <el-table v-loading="loading" :data="list" style="width: 100%">
        <el-table-column prop="title" label="商品" min-width="180" />

        <el-table-column label="拼团价" width="110">
          <template #default="{ row }">
            <span class="group-price">¥{{ row.groupPrice }}</span>
          </template>
        </el-table-column>

        <el-table-column label="成团人数" width="100">
          <template #default="{ row }">{{ row.targetCount }} 人</template>
        </el-table-column>

        <el-table-column label="活动时间" min-width="200">
          <template #default="{ row }">
            <div class="time-cell">
              <span>{{ formatDate(row.startTime) }}</span>
              <span class="time-sep">至</span>
              <span>{{ formatDate(row.endTime) }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="拼团数据" min-width="200">
          <template #default="{ row }">
            <div class="count-cell">
              <span class="count-chip running">进行中 {{ row.runningCount ?? 0 }}</span>
              <span class="count-chip success">成功 {{ row.successCount ?? 0 }}</span>
              <span class="count-chip fail">失败 {{ row.failCount ?? 0 }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="tag" :class="row.status === 1 ? 'on' : 'off'">
              {{ row.status === 1 ? '启用中' : '已停用' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="110" align="right">
          <template #default="{ row }">
            <el-button
              link
              :type="row.status === 1 ? 'danger' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无拼团活动" :image-size="70" />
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

    <el-dialog v-model="dialogVisible" title="创建拼团活动" width="520px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="100px">
        <el-form-item label="商品" prop="spuId">
          <el-select
            v-model="form.spuId"
            :loading="spuLoading"
            placeholder="请选择商品"
            style="width: 100%"
            @change="handleSpuChange"
          >
            <el-option
              v-for="spu in spus"
              :key="spu.id"
              :label="spu.title"
              :value="spu.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="商品规格" prop="skuId">
          <el-select
            v-model="form.skuId"
            :loading="skuLoading"
            :disabled="!form.spuId"
            placeholder="请先选择商品"
            style="width: 100%"
          >
            <el-option
              v-for="sku in skus"
              :key="sku.id"
              :label="`${sku.specs}（¥${sku.price}）`"
              :value="sku.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="拼团价" prop="groupPrice">
          <el-input v-model="form.groupPrice" placeholder="需小于等于规格价格，最多两位小数" />
        </el-form-item>
        <el-form-item label="成团人数" prop="targetCount">
          <el-input-number v-model="form.targetCount" :min="2" :max="99" />
        </el-form-item>
        <el-form-item label="成团期限" prop="expireHours">
          <el-input-number v-model="form.expireHours" :min="4" :max="24" />
          <span class="form-tip">小时（4~24）</span>
        </el-form-item>
        <el-form-item label="活动时间" prop="timeRange">
          <el-date-picker
            v-model="form.timeRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.merchant-groupons {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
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

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
  margin-bottom: 16px;
}

.tabs {
  display: flex;
  gap: 4px;
}

.tab {
  padding: 7px 16px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: #666;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.tab:hover {
  color: var(--color-brand);
  background: var(--color-brand-tint);
}

.tab.active {
  color: var(--color-brand);
  background: var(--color-brand-tint);
  font-weight: 600;
}

.table-panel {
  padding: 10px 16px 16px;
}

.group-price {
  font-weight: 600;
  color: var(--color-brand);
}

.time-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #666;
  flex-wrap: wrap;
}

.time-sep {
  color: var(--color-label-tertiary);
}

.count-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.count-chip {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
}

.count-chip.running {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.count-chip.success {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.count-chip.fail {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.tag {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
}

.tag.on {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.tag.off {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.form-tip {
  margin-left: 8px;
  font-size: 12px;
  color: #999;
}

.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
