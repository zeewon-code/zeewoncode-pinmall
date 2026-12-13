<script setup>
import { nextTick, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAddresses,
  addAddress,
  updateAddress,
  deleteAddress,
  setDefaultAddress
} from '@/api/address'

const loading = ref(false)
const addresses = ref([])

const dialogVisible = ref(false)
const dialogTitle = ref('新增收货地址')
const editingId = ref(null)
const formRef = ref()
const saving = ref(false)

const form = reactive({
  receiverName: '',
  receiverPhone: '',
  province: '',
  city: '',
  district: '',
  detail: '',
  isDefault: false
})

const rules = {
  receiverName: [
    { required: true, message: '请输入收件人名称', trigger: 'blur' },
    { pattern: /^\S+$/, message: '收件人名称不能包含空格', trigger: 'blur' },
    { min: 1, max: 10, message: '收件人名称长度为 1~10 位', trigger: 'blur' }
  ],
  receiverPhone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  province: [
    { required: true, message: '请输入省份', trigger: 'blur' },
    { pattern: /^\S+$/, message: '省份不能包含空格', trigger: 'blur' }
  ],
  city: [
    { required: true, message: '请输入城市', trigger: 'blur' },
    { pattern: /^\S+$/, message: '城市不能包含空格', trigger: 'blur' }
  ],
  district: [
    { required: true, message: '请输入区县', trigger: 'blur' },
    { pattern: /^\S+$/, message: '区县不能包含空格', trigger: 'blur' }
  ],
  detail: [
    { required: true, message: '请输入详细地址', trigger: 'blur' },
    { pattern: /^\S+$/, message: '详细地址不能包含空格', trigger: 'blur' }
  ]
}

async function fetchAddresses() {
  loading.value = true
  try {
    addresses.value = (await getAddresses()) || []
  } catch (e) {
    addresses.value = []
  } finally {
    loading.value = false
  }
}

fetchAddresses()

function resetForm() {
  Object.assign(form, {
    receiverName: '',
    receiverPhone: '',
    province: '',
    city: '',
    district: '',
    detail: '',
    isDefault: false
  })
  nextTick(() => formRef.value?.clearValidate())
}

function openCreate() {
  editingId.value = null
  dialogTitle.value = '新增收货地址'
  resetForm()
  dialogVisible.value = true
}

function openEdit(addr) {
  editingId.value = addr.id
  dialogTitle.value = '编辑收货地址'
  Object.assign(form, {
    receiverName: addr.receiverName,
    receiverPhone: addr.receiverPhone,
    province: addr.province,
    city: addr.city,
    district: addr.district,
    detail: addr.detail,
    isDefault: Boolean(addr.isDefault)
  })
  dialogVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = { ...form }
    if (editingId.value) {
      await updateAddress(editingId.value, payload)
      ElMessage.success('地址已更新')
    } else {
      await addAddress(payload)
      ElMessage.success('地址已添加')
    }
    dialogVisible.value = false
    await fetchAddresses()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function handleSetDefault(addr) {
  if (addr.isDefault) return
  try {
    await setDefaultAddress(addr.id)
    ElMessage.success('已设为默认地址')
    await fetchAddresses()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handleDelete(addr) {
  try {
    await ElMessageBox.confirm('确定删除该收货地址吗？', '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await deleteAddress(addr.id)
    ElMessage.success('地址已删除')
    await fetchAddresses()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}
</script>

<template>
  <div class="address-page">
    <header class="page-head">
      <div class="head-left">
        <h1>收货地址</h1>
        <p class="page-subtitle">
          {{ addresses.length ? `共 ${addresses.length} 个地址` : '管理你的收货地址' }}
        </p>
      </div>
      <button type="button" class="primary-btn" @click="openCreate">+ 新增地址</button>
    </header>

    <router-link to="/profile" class="back-link">
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
      个人中心
    </router-link>

    <div v-if="loading" class="address-list">
      <div v-for="n in 2" :key="n" class="panel address-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-line w60" />
      </div>
    </div>

    <div v-else-if="addresses.length" class="address-list">
      <article v-for="addr in addresses" :key="addr.id" class="panel address-card">
        <div class="card-main">
          <div class="addr-top">
            <span class="addr-name">{{ addr.receiverName }}</span>
            <span class="addr-phone">{{ addr.receiverPhone }}</span>
            <span v-if="addr.isDefault" class="default-tag">默认</span>
          </div>
          <p class="addr-detail">
            {{ addr.province }}{{ addr.city }}{{ addr.district }} {{ addr.detail }}
          </p>
        </div>
        <div class="card-actions">
          <button
            v-if="!addr.isDefault"
            type="button"
            class="action-btn"
            @click="handleSetDefault(addr)"
          >
            设为默认
          </button>
          <button type="button" class="action-btn" @click="openEdit(addr)">编辑</button>
          <button type="button" class="action-btn danger" @click="handleDelete(addr)">
            删除
          </button>
        </div>
      </article>
    </div>

    <div v-else class="panel empty-panel">
      <el-empty description="还没有收货地址">
        <el-button type="danger" round @click="openCreate">新增地址</el-button>
      </el-empty>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="收件人" prop="receiverName">
          <el-input v-model="form.receiverName" maxlength="10" placeholder="请输入收件人（不含空格）" />
        </el-form-item>
        <el-form-item label="手机号" prop="receiverPhone">
          <el-input v-model="form.receiverPhone" maxlength="11" placeholder="请输入手机号" />
        </el-form-item>
        <div class="form-grid three">
          <el-form-item label="省份" prop="province">
            <el-input v-model="form.province" placeholder="如：广东省" />
          </el-form-item>
          <el-form-item label="城市" prop="city">
            <el-input v-model="form.city" placeholder="如：深圳市" />
          </el-form-item>
          <el-form-item label="区县" prop="district">
            <el-input v-model="form.district" placeholder="如：南山区" />
          </el-form-item>
        </div>
        <el-form-item label="详细地址" prop="detail">
          <el-input v-model="form.detail" placeholder="街道、门牌号等（不含空格）" />
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="form.isDefault">设为默认地址</el-checkbox>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.address-page {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
}

.page-head h1 {
  margin: 0;
  font-size: 32px;
  line-height: 1.15;
  font-weight: 700;
  letter-spacing: -0.5px;
  color: var(--color-label);
}

.page-subtitle {
  margin: 6px 0 0;
  font-size: 15px;
  color: var(--color-label-secondary);
}

.primary-btn {
  height: 38px;
  padding: 0 18px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  color: #fff;
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out);
}

.primary-btn:hover {
  opacity: 0.9;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 36px;
  margin-top: var(--space-2);
  color: var(--color-brand);
  font-size: 15px;
}

.back-link svg {
  width: 20px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.address-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.address-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
  padding: var(--space-4) var(--space-5);
  animation: rise var(--motion-base) var(--ease-out) backwards;
}

.card-main {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.addr-top {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
}

.addr-name {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-label);
}

.addr-phone {
  font-size: 14px;
  color: var(--color-label-secondary);
  font-variant-numeric: tabular-nums;
}

.default-tag {
  padding: 1px 8px;
  border-radius: 6px;
  background: var(--color-brand);
  color: #fff;
  font-size: 11px;
}

.addr-detail {
  margin: 0;
  font-size: 14px;
  line-height: 1.55;
  color: var(--color-label-secondary);
}

.card-actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-shrink: 0;
}

.action-btn {
  height: 34px;
  padding: 0 14px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-bg);
  color: var(--color-label);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out);
}

.action-btn:hover {
  background: #e9e9ee;
}

.action-btn.danger {
  background: transparent;
  color: var(--color-brand);
}

.action-btn.danger:hover {
  background: var(--color-brand-tint);
}

.empty-panel {
  margin-top: var(--space-4);
  padding: 48px 0;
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

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 var(--space-4);
}

.form-grid.three {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.skeleton-card {
  animation: none;
}

.sk {
  background: #ececf1;
  border-radius: 8px;
  animation: pulse 1.4s ease-in-out infinite;
}

.sk-line {
  height: 12px;
  margin-bottom: 10px;
}

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
}

@keyframes rise {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes pulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.55;
  }
}

@media (max-width: 768px) {
  .page-head h1 {
    font-size: 28px;
  }

  .address-card {
    padding: var(--space-4);
  }

  .card-actions {
    width: 100%;
  }

  .action-btn {
    flex: 1;
  }

  .form-grid,
  .form-grid.three {
    grid-template-columns: 1fr;
  }
}
</style>
