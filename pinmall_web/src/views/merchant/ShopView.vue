<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getMyShop, updateMyShop, updateShopStatus } from '@/api/merchant/merchant'
import ImageUploader from '@/components/ImageUploader.vue'

const loading = ref(false)
const saving = ref(false)
const updatingStatus = ref(false)
const shop = ref(null)
const businessOpen = ref(false)
const logoBroken = ref(false)
const formRef = ref()

const form = reactive({
  shopName: '',
  logo: ''
})

const rules = {
  shopName: [
    { required: true, message: '请输入店铺名称', trigger: 'blur' },
    { min: 1, max: 10, message: '店铺名称长度为 1~10 位', trigger: 'blur' },
    { pattern: /^\S+$/, message: '店铺名称不能包含空格', trigger: 'blur' }
  ],
  logo: [
    { required: true, message: '请上传店铺 Logo', trigger: 'change' },
    {
      pattern: /^(https?:\/\/|\/uploads\/)\S+$/,
      message: 'Logo 地址格式不正确',
      trigger: 'blur'
    }
  ]
}

const statusText = computed(() => {
  if (!shop.value) return '-'
  if (shop.value.status === 1) return '营业中'
  if (shop.value.status === 0) return '已打烊'
  return '审核中'
})

const logoText = computed(() => (shop.value?.shopName || '店').slice(0, 1))

async function loadShop() {
  loading.value = true
  try {
    shop.value = await getMyShop()
    form.shopName = shop.value?.shopName || ''
    form.logo = shop.value?.logo || ''
    businessOpen.value = shop.value?.status === 1
    logoBroken.value = false
  } catch (e) {
    shop.value = null
  } finally {
    loading.value = false
  }
}

async function handleSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    await updateMyShop({ shopName: form.shopName, logo: form.logo })
    ElMessage.success('店铺信息已更新')
    await loadShop()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function handleStatusChange(value) {
  updatingStatus.value = true
  try {
    await updateShopStatus(value ? 1 : 0)
    if (shop.value) {
      shop.value.status = value ? 1 : 0
    }
    ElMessage.success(value ? '店铺已开始营业' : '店铺已打烊')
  } catch (e) {
    businessOpen.value = !value
  } finally {
    updatingStatus.value = false
  }
}

onMounted(loadShop)
</script>

<template>
  <div class="merchant-shop">
    <div class="page-head">
      <h1>店铺信息</h1>
      <span class="head-sub">维护店铺名称与 Logo，控制营业状态</span>
    </div>

    <div v-if="loading" class="panel loading-panel">
      <div class="sk sk-line w40" />
      <div class="sk sk-block" />
      <div class="sk sk-line w60" />
    </div>

    <template v-else-if="shop">
      <div class="panel overview-panel">
        <div class="shop-logo">
          <img
            v-if="shop.logo && !logoBroken"
            :src="shop.logo"
            alt="店铺 Logo"
            @error="logoBroken = true"
          />
          <span v-else class="logo-fallback">{{ logoText }}</span>
        </div>

        <div class="shop-info">
          <div class="shop-title-row">
            <h2>{{ shop.shopName }}</h2>
            <span class="status-badge" :class="{ on: shop.status === 1 }">
              {{ statusText }}
            </span>
          </div>
          <p class="shop-meta">店铺编号：{{ shop.id }}</p>
        </div>

        <div class="status-switch">
          <span class="switch-label">营业状态</span>
          <el-switch
            v-model="businessOpen"
            :loading="updatingStatus"
            active-text="营业中"
            inactive-text="打烊"
            @change="handleStatusChange"
          />
        </div>
      </div>

      <div class="panel form-panel">
        <div class="panel-head">编辑店铺信息</div>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
          <el-form-item label="店铺名称" prop="shopName">
            <el-input
              v-model="form.shopName"
              maxlength="10"
              show-word-limit
              placeholder="1~10 位，不含空格"
            />
          </el-form-item>
          <el-form-item label="店铺 Logo" prop="logo">
            <ImageUploader v-model="form.logo" scene="shop" :limit="1" />
          </el-form-item>
          <el-button class="save-btn" type="primary" :loading="saving" @click="handleSave">
            保存修改
          </el-button>
        </el-form>
      </div>
    </template>

    <div v-else class="panel empty-panel">
      <el-empty description="暂无店铺信息" />
    </div>
  </div>
</template>

<style scoped>
.merchant-shop {
  width: 100%;
  max-width: 820px;
}

.page-head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 18px;
}

.page-head h1 {
  margin: 0;
  font-size: 22px;
  color: #222;
}

.head-sub {
  font-size: 13px;
  color: #999;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
  padding: 22px 24px;
  margin-bottom: 16px;
}

.overview-panel {
  display: flex;
  align-items: center;
  gap: 18px;
}

.shop-logo {
  width: 64px;
  height: 64px;
  flex-shrink: 0;
  border-radius: 16px;
  overflow: hidden;
  background: #f7f8fa;
  border: 1px solid var(--color-separator);
}

.shop-logo img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.logo-fallback {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, var(--color-brand), var(--color-brand));
  color: #fff;
  font-size: 26px;
  font-weight: 700;
}

.shop-info {
  flex: 1;
  min-width: 0;
}

.shop-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.shop-title-row h2 {
  margin: 0;
  font-size: 20px;
  color: #222;
}

.status-badge {
  padding: 2px 10px;
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 12px;
}

.status-badge.on {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.shop-meta {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--color-label-secondary);
}

.status-switch {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.switch-label {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.panel-head {
  margin-bottom: 16px;
  font-size: 16px;
  font-weight: 600;
  color: #222;
}

.logo-preview {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 4px 0 20px;
}

.preview-label {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.logo-preview img,
.preview-fallback {
  width: 52px;
  height: 52px;
  border-radius: 12px;
  border: 1px solid var(--color-separator);
  object-fit: cover;
  display: block;
}

.preview-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #ffb199, var(--color-brand));
  color: #fff;
  font-size: 20px;
  font-weight: 700;
  border: none;
}

.save-btn {
  min-width: 140px;
  height: 40px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(135deg, var(--color-brand), var(--color-brand));
  font-weight: 600;
}

.empty-panel {
  padding: 48px 0;
}

.sk {
  background: linear-gradient(90deg, var(--color-bg) 25%, #e9ebef 37%, var(--color-bg) 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 14px;
  border-radius: 7px;
  margin-bottom: 16px;
}

.sk-block {
  height: 80px;
  border-radius: 12px;
  margin-bottom: 16px;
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

@media (max-width: 700px) {
  .overview-panel {
    flex-wrap: wrap;
  }

  .status-switch {
    width: 100%;
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
  }
}
</style>
