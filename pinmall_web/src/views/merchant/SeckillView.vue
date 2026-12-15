<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getSeckillActivities,
  createSeckillActivity,
  updateSeckillActivity,
  updateSeckillStatus,
  deleteSeckillActivity
} from '@/api/merchant/seckill'
import { getMerchantSpus, getMerchantSpuDetail } from '@/api/merchant/spu'

const loading = ref(false)
const list = ref([])
const dialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref()
const spuOptions = ref([])
const spuLoading = ref(false)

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

function newItem() {
  return {
    spuId: null,
    skuId: null,
    skuOptions: [],
    skusLoading: false,
    seckillPrice: null,
    stock: 10,
    perUserLimit: 1
  }
}

const form = reactive({
  title: '',
  timeRange: [],
  items: [newItem()]
})

const rules = {
  title: [{ required: true, message: '请输入活动名称', trigger: 'blur' }],
  timeRange: [{ required: true, message: '请选择活动时间', trigger: 'change' }]
}

const skuCount = computed(() =>
  list.value.reduce((total, activity) => total + (activity.skus?.length || 0), 0)
)

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function toInputValue(date) {
  const pad = (num) => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(
    date.getHours()
  )}:${pad(date.getMinutes())}:00`
}

function resetForm() {
  const now = new Date()
  const end = new Date(now.getTime() + 24 * 60 * 60 * 1000)
  form.title = ''
  form.timeRange = [toInputValue(now), toInputValue(end)]
  form.items = [newItem()]
}

function openCreate() {
  editingId.value = null
  resetForm()
  loadSpuOptions()
  dialogVisible.value = true
}

async function openEdit(row) {
  editingId.value = row.id
  form.title = row.title
  form.timeRange = [toRangeValue(row.startTime), toRangeValue(row.endTime)]
  form.items = (row.skus || []).map((sku) => ({
    spuId: sku.spuId,
    skuId: sku.skuId,
    skuOptions: [],
    skusLoading: false,
    seckillPrice: sku.seckillPrice,
    stock: sku.totalStock,
    perUserLimit: sku.perUserLimit
  }))
  if (!form.items.length) {
    form.items = [newItem()]
  }
  formRef.value?.clearValidate()
  dialogVisible.value = true
  loadSpuOptions()
  form.items.forEach((item) => loadItemSkuOptions(item))
}

function toRangeValue(value) {
  if (!value) return ''
  return String(value).slice(0, 19)
}

async function removeActivity(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除活动「${row.title}」吗？删除后商家端与买家端都不再展示，历史订单仍可正常退款。`,
      '删除秒杀活动',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteSeckillActivity(row.id)
    ElMessage.success('已删除')
    await fetchList()
  } catch (e) {
    ElMessage.error(e?.message || '删除失败')
  }
}

function canEdit(row) {
  return row.startTime ? new Date(row.startTime).getTime() > Date.now() : false
}

/** 活动结束后归还未售出的商品数量 */
function unsoldStock(row) {
  return (row.skus || []).reduce((sum, sku) => sum + Number(sku.stock || 0), 0)
}

async function loadSpuOptions() {
  spuLoading.value = true
  try {
    const data = await getMerchantSpus({ page: 1, size: 200, status: 1 })
    spuOptions.value = data?.records || []
  } catch (e) {
    spuOptions.value = []
  } finally {
    spuLoading.value = false
  }
}

async function handleSpuChange(item) {
  item.skuId = null
  item.skuOptions = []
  await loadItemSkuOptions(item)
}

async function loadItemSkuOptions(item) {
  if (!item.spuId) return
  item.skusLoading = true
  try {
    const data = await getMerchantSpuDetail(item.spuId)
    item.skuOptions = data?.skus || []
  } catch (e) {
    item.skuOptions = []
  } finally {
    item.skusLoading = false
  }
}

function formatSkuLabel(sku) {
  let specs = sku?.specs || ''
  try {
    const parsed = JSON.parse(specs)
    if (parsed && typeof parsed === 'object') {
      specs = Object.values(parsed).join(' / ')
    }
  } catch (e) {
    // 非 JSON 规格原样展示
  }
  return specs ? `${specs}（¥${sku.price}）` : `规格 ${sku?.id}（¥${sku?.price}）`
}

function addItem() {
  form.items.push(newItem())
}

function removeItem(index) {
  if (form.items.length <= 1) {
    ElMessage.warning('至少保留一个秒杀商品')
    return
  }
  form.items.splice(index, 1)
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (!form.timeRange?.[0] || !form.timeRange?.[1]) {
    ElMessage.warning('请选择活动时间')
    return
  }
  if (!form.items.length) {
    ElMessage.warning('至少添加一个秒杀商品')
    return
  }

  const seen = new Set()
  for (let i = 0; i < form.items.length; i += 1) {
    const item = form.items[i]
    if (!item.spuId) {
      ElMessage.warning(`第 ${i + 1} 行请选择商品`)
      return
    }
    const skuId = Number(item.skuId)
    if (!skuId) {
      ElMessage.warning(`第 ${i + 1} 行请选择商品规格`)
      return
    }
    if (seen.has(skuId)) {
      ElMessage.warning(`规格编号 ${skuId} 重复添加`)
      return
    }
    seen.add(skuId)
    if (!(Number(item.seckillPrice) > 0)) {
      ElMessage.warning(`第 ${i + 1} 行秒杀价必须大于 0`)
      return
    }
    if (!(Number(item.stock) >= 1)) {
      ElMessage.warning(`第 ${i + 1} 行库存至少为 1`)
      return
    }
    if (!(Number(item.perUserLimit) >= 1)) {
      ElMessage.warning(`第 ${i + 1} 行限购至少为 1`)
      return
    }
  }

  const payload = {
    title: form.title.trim(),
    startTime: form.timeRange[0],
    endTime: form.timeRange[1],
    items: form.items.map((item) => ({
      skuId: Number(item.skuId),
      seckillPrice: Number(item.seckillPrice),
      stock: Number(item.stock),
      perUserLimit: Number(item.perUserLimit)
    }))
  }

  saving.value = true
  try {
    if (editingId.value) {
      await updateSeckillActivity(editingId.value, payload)
      ElMessage.success('秒杀活动已更新')
    } else {
      await createSeckillActivity(payload)
      ElMessage.success('秒杀活动创建成功，商品已上架')
    }
    dialogVisible.value = false
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row) {
  const next = row.status === 1 ? 0 : 1
  const action = next === 1 ? '启用' : '停用'
  try {
    await ElMessageBox.confirm(`确定${action}活动「${row.title}」吗？`, '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await updateSeckillStatus(row.id, next)
    ElMessage.success(`${action}成功`)
    await fetchList()
  } catch (e) {
    // 拦截器已提示
  }
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getSeckillActivities()
    list.value = data || []
  } catch (e) {
    list.value = []
  } finally {
    loading.value = false
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="merchant-seckill">
    <div class="page-head">
      <div class="head-left">
        <h1>秒杀管理</h1>
        <span class="head-count">
          共 {{ list.length }} 场活动 · {{ skuCount }} 个秒杀商品（仅本店铺）
        </span>
      </div>
      <div class="head-actions">
        <el-button :loading="loading" @click="fetchList">刷新</el-button>
        <el-button type="primary" @click="openCreate">创建秒杀活动</el-button>
      </div>
    </div>

    <div class="panel table-panel">
      <el-table v-loading="loading" :data="list" row-key="id" style="width: 100%">
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="expand-wrap">
              <el-table :data="row.skus || []" size="small" class="sku-table">
                <el-table-column prop="seckillSkuId" label="秒杀商品编号" width="110" />
                <el-table-column prop="skuId" label="规格编号" width="90" />
                <el-table-column label="图片" width="80">
                  <template #default="{ row: sku }">
                    <el-image
                      v-if="sku.image"
                      :src="sku.image"
                      :preview-src-list="[sku.image]"
                      preview-teleported
                      fit="cover"
                      class="sku-image"
                    >
                      <template #error>
                        <span class="sku-image-empty">无图</span>
                      </template>
                    </el-image>
                    <span v-else class="sku-image-empty">无图</span>
                  </template>
                </el-table-column>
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
            <div v-if="row.phase === 'ENDED' && unsoldStock(row) > 0" class="ended-tip">
              未售出 {{ unsoldStock(row) }} 件已归还商品库存
            </div>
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

        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <span class="status-dot" :class="row.status === 1 ? 'on' : 'off'">
              {{ row.status === 1 ? '启用' : '停用' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="160" align="right">
          <template #default="{ row }">
            <el-button
              v-if="canEdit(row)"
              link
              type="primary"
              @click="openEdit(row)"
            >
              编辑
            </el-button>
            <el-button
              v-if="row.phase !== 'ENDED'"
              link
              :type="row.status === 1 ? 'danger' : 'primary'"
              @click="toggleStatus(row)"
            >
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button
              v-if="row.status === 0"
              link
              type="danger"
              @click="removeActivity(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无秒杀活动，点击右上角创建" :image-size="70" />
        </template>
      </el-table>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑秒杀活动' : '创建秒杀活动'"
      width="1000px"
      append-to-body
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="活动名称" prop="title">
          <el-input v-model="form.title" maxlength="64" placeholder="如：店铺双十二限时秒杀" />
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

        <el-form-item label="秒杀商品">
          <div class="item-list">
            <div class="item-header">
              <span class="item-index-placeholder" />
              <span class="item-col-label">商品</span>
              <span class="item-col-label">规格</span>
              <span class="item-col-label">秒杀价</span>
              <span class="item-col-label">秒杀数量</span>
              <span class="item-col-label">限制用户可购买的数量</span>
              <span class="item-col-label" />
            </div>
            <div v-for="(item, index) in form.items" :key="index" class="item-row">
              <div class="item-index">{{ index + 1 }}</div>
              <el-select
                v-model="item.spuId"
                class="item-field"
                placeholder="选择商品"
                filterable
                :loading="spuLoading"
                @change="handleSpuChange(item)"
              >
                <el-option
                  v-for="spu in spuOptions"
                  :key="spu.id"
                  :label="spu.title"
                  :value="spu.id"
                />
              </el-select>
              <el-select
                v-model="item.skuId"
                class="item-field"
                placeholder="选择规格"
                :loading="item.skusLoading"
              >
                <el-option
                  v-for="sku in item.skuOptions"
                  :key="sku.id"
                  :label="formatSkuLabel(sku)"
                  :value="sku.id"
                />
              </el-select>
              <el-input
                v-model="item.seckillPrice"
                class="item-field"
                placeholder="秒杀价"
              >
                <template #prepend>¥</template>
              </el-input>
              <el-input-number
                v-model="item.stock"
                class="item-field"
                :min="1"
                :max="999999"
                controls-position="right"
              />
              <el-input-number
                v-model="item.perUserLimit"
                class="item-field"
                :min="1"
                :max="10"
                controls-position="right"
              />
              <el-button link type="danger" @click="removeItem(index)">删除</el-button>
            </div>
            <div class="item-tip">
              先选择商品，再选择商品规格，填写秒杀价、秒杀数量和每人限购；
              只能选择本店铺商品，且秒杀价需低于原价。
              设置的秒杀数量会立即从商品库存中划走，活动结束或停用时自动归还。
            </div>
            <el-button plain class="add-item-btn" @click="addItem">+ 添加商品</el-button>
          </div>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">
          {{ editingId ? '保存修改' : '创建并上架' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.merchant-seckill {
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

.head-actions {
  display: flex;
  gap: 10px;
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

.ended-tip {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}

.sku-image {
  width: 48px;
  height: 48px;
  border-radius: 6px;
}

.sku-image-empty {
  font-size: 12px;
  color: #c0c4cc;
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

.time-text {
  font-size: 12px;
  color: #666;
}

.status-dot {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
}

.status-dot.on {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.status-dot.off {
  background: var(--color-bg);
  color: var(--color-label-secondary);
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

.item-list {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.item-header,
.item-row {
  display: grid;
  grid-template-columns: 24px minmax(150px, 1.5fr) minmax(130px, 1.2fr) 110px 100px 150px 40px;
  gap: 8px;
  align-items: center;
}

.item-header {
  padding: 0 10px 2px;
}

.item-row {
  padding: 10px;
  border: 1px solid var(--color-separator);
  border-radius: 10px;
  background: #fcfcfd;
}

.item-row > * {
  min-width: 0;
}

.item-col-label {
  font-size: 12px;
  color: var(--color-label-secondary);
  white-space: nowrap;
}

.item-index-placeholder {
  width: 22px;
}

.item-index {
  width: 22px;
  height: 22px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--color-info-tint);
  color: var(--color-info);
  font-size: 11px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.item-field {
  width: 100%;
  min-width: 0;
}

.item-row .el-button {
  justify-self: center;
  padding: 0;
}

.item-tip {
  font-size: 12px;
  color: var(--color-label-secondary);
  line-height: 1.6;
}

.add-item-btn {
  align-self: flex-start;
}
</style>
