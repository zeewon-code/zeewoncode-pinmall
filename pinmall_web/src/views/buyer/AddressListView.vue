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
    <div class="page-head">
      <div class="head-left">
        <h1>收货地址</h1>
        <span v-if="addresses.length" class="head-count">共 {{ addresses.length }} 个</span>
      </div>
      <div class="head-right">
        <router-link to="/profile" class="back-link">← 返回个人中心</router-link>
        <button type="button" class="add-btn" @click="openCreate">+ 新增地址</button>
      </div>
    </div>

    <div v-if="loading" class="loading-wrap">
      <div v-for="n in 2" :key="n" class="panel address-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-line w60" />
      </div>
    </div>

    <div v-else-if="addresses.length" class="address-list">
      <div v-for="addr in addresses" :key="addr.id" class="panel address-card">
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
      </div>
    </div>

    <div v-else class="panel empty-panel">
      <el-empty description="还没有收货地址">
        <el-button type="danger" round @click="openCreate">新增地址</el-button>
      </el-empty>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="收件人" prop="receiverName">
          <el-input v-model="form.receiverName" maxlength="10" placeholder="请输入收件人（不含空格）" />
        </el-form-item>
        <el-form-item label="手机号" prop="receiverPhone">
          <el-input v-model="form.receiverPhone" maxlength="11" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="省份" prop="province">
          <el-input v-model="form.province" placeholder="如：广东省" />
        </el-form-item>
        <el-form-item label="城市" prop="city">
          <el-input v-model="form.city" placeholder="如：深圳市" />
        </el-form-item>
        <el-form-item label="区县" prop="district">
          <el-input v-model="form.district" placeholder="如：南山区" />
        </el-form-item>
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
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
  flex-wrap: wrap;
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

.head-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.back-link {
  font-size: 13px;
  color: #e02e24;
}

.back-link:hover {
  text-decoration: underline;
}

.add-btn {
  height: 34px;
  padding: 0 20px;
  border: none;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  box-shadow: 0 6px 14px rgba(224, 46, 36, 0.22);
  transition: all 0.2s;
}

.add-btn:hover {
  transform: translateY(-1px);
  box-shadow: 0 9px 18px rgba(224, 46, 36, 0.28);
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.address-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.address-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 18px 20px;
}

.card-main {
  flex: 1;
  min-width: 0;
}

.addr-top {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.addr-name {
  font-size: 15px;
  font-weight: 600;
  color: #333;
}

.addr-phone {
  font-size: 13px;
  color: #777;
}

.default-tag {
  padding: 2px 9px;
  border-radius: 999px;
  background: #fff1f0;
  color: #e02e24;
  font-size: 12px;
  font-weight: 500;
}

.addr-detail {
  margin: 8px 0 0;
  font-size: 14px;
  line-height: 1.6;
  color: #666;
  word-break: break-all;
}

.card-actions {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 8px;
}

.action-btn {
  height: 30px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid #e8e8e8;
  background: #fff;
  color: #666;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.action-btn:hover {
  border-color: #ffb3ab;
  color: #e02e24;
}

.action-btn.danger:hover {
  background: #fff5f3;
}

.empty-panel {
  padding: 48px 0;
}

.loading-wrap {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.skeleton-card {
  padding: 20px;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 14px;
  border-radius: 7px;
  margin-bottom: 14px;
}

.w40 {
  width: 40%;
}

.w60 {
  width: 60%;
}

@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

@media (max-width: 768px) {
  .address-card {
    align-items: flex-start;
    flex-direction: column;
    padding: 14px;
  }

  .card-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
