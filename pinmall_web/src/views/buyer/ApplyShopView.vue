<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { applyShop, getShopApplyStatus, activateShop } from '@/api/shop'
import ImageUploader from '@/components/ImageUploader.vue'

const router = useRouter()
const userStore = useUserStore()

const formRef = ref()
const submitting = ref(false)
const activating = ref(false)
const statusLoading = ref(true)
const applyStatus = ref(null)
const form = reactive({
  shopName: '',
  logo: ''
})

const auditStatus = computed(() => applyStatus.value?.auditStatus ?? null)
const shopStatus = computed(() => applyStatus.value?.status ?? null)
const isPending = computed(() => auditStatus.value === 0)
const isRejected = computed(() => auditStatus.value === 2)
const isApproved = computed(
  () => auditStatus.value === 1 && shopStatus.value === 0
)
const isActivated = computed(
  () => auditStatus.value === 1 && shopStatus.value === 1
)

const rules = {
  shopName: [
    { required: true, message: '请输入店铺名称', trigger: 'blur' },
    { min: 2, max: 10, message: '店铺名称长度为 2~10 个字符', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value && /\s/.test(value)) {
          return callback(new Error('店铺名称不能包含空白字符'))
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  logo: [{ required: true, message: '请上传店铺头像', trigger: 'change' }]
}

async function loadStatus() {
  statusLoading.value = true
  try {
    applyStatus.value = await getShopApplyStatus()
  } catch (e) {
    applyStatus.value = null
  } finally {
    statusLoading.value = false
  }
}

onMounted(loadStatus)

async function submitApply() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    applyStatus.value = await applyShop({
      shopName: form.shopName.trim(),
      logo: form.logo
    })
    ElMessage.success('开店申请已提交，请等待管理员审核')
    form.shopName = ''
    form.logo = ''
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function handleActivate() {
  activating.value = true
  try {
    await activateShop()
    userStore.updateProfile({ userType: 2 })
    await ElMessageBox.alert(
      `店铺「${applyStatus.value?.shopName || ''}」已开通，可以进入商家中心发布商品了。`,
      '开店成功',
      {
        type: 'success',
        confirmButtonText: '进入商家中心',
        showClose: false
      }
    )
    router.replace('/merchant')
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    activating.value = false
  }
}

function handleCancel() {
  router.push('/profile')
}
</script>

<template>
  <div class="apply-shop-page">
    <router-link to="/profile" class="back-link">
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
      个人中心
    </router-link>

    <section class="panel apply-card">
      <div class="card-head">
        <h1>申请开店</h1>
        <p class="subtitle">提交申请后由平台管理员审核，审核通过即可开店</p>
      </div>

      <div v-if="statusLoading" v-loading="true" class="status-loading" />

      <template v-else>
        <div v-if="isPending" class="status-panel">
          <span class="status-icon pending">
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <circle cx="12" cy="12" r="9" />
              <path d="M12 7v5l3 2" />
            </svg>
          </span>
          <h2>申请审核中</h2>
          <p>店铺「{{ applyStatus.shopName }}」的开店申请已提交，请等待平台管理员审核。</p>
          <p class="status-tip">审核结果会通过消息中心通知你，请耐心等待。</p>
          <button type="button" class="ghost-btn" @click="handleCancel">返回个人中心</button>
        </div>

        <div v-else-if="isApproved" class="status-panel">
          <span class="status-icon success">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
          </span>
          <h2>审核已通过</h2>
          <p>店铺「{{ applyStatus.shopName }}」已通过审核，点击下方按钮即可正式开店。</p>
          <button type="button" class="primary-btn" :disabled="activating" @click="handleActivate">
            {{ activating ? '开通中…' : '立即开店' }}
          </button>
        </div>

        <div v-else-if="isActivated" class="status-panel">
          <span class="status-icon success">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
          </span>
          <h2>店铺已开通</h2>
          <p>店铺「{{ applyStatus.shopName }}」正在营业中。</p>
          <button type="button" class="primary-btn" @click="router.replace('/merchant')">
            进入商家中心
          </button>
        </div>

        <template v-else>
          <div class="notice" :class="{ error: isRejected }">
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <circle cx="12" cy="12" r="9" />
              <path d="M12 8h.01M11 12h1v4h1" />
            </svg>
            <span v-if="isRejected">
              上次申请未通过：{{ applyStatus.auditRemark || '资料不符合要求' }}
            </span>
            <span v-else>
              提交申请后账号仍保持买家身份，管理员审核通过后需要你再次确认开店。
            </span>
          </div>

          <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
            <el-form-item label="店铺头像" prop="logo">
              <ImageUploader v-model="form.logo" scene="shop" :limit="1" />
            </el-form-item>
            <el-form-item label="店铺名称" prop="shopName">
              <el-input
                v-model="form.shopName"
                maxlength="10"
                show-word-limit
                placeholder="2~10 个字符，不能包含空格"
              />
            </el-form-item>
            <div class="form-actions">
              <button type="button" class="primary-btn" :disabled="submitting" @click="submitApply">
                {{ submitting ? '提交中…' : (isRejected ? '重新提交申请' : '提交申请') }}
              </button>
              <button type="button" class="ghost-btn" @click="handleCancel">取消</button>
            </div>
          </el-form>
        </template>
      </template>
    </section>
  </div>
</template>

<style scoped>
.apply-shop-page {
  width: 100%;
  max-width: 720px;
  margin: 0 auto;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 36px;
  margin-bottom: var(--space-3);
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

.apply-card {
  padding: var(--space-5);
}

.card-head h1 {
  margin: 0;
  font-size: 28px;
  line-height: 1.2;
  font-weight: 700;
  letter-spacing: -0.4px;
  color: var(--color-label);
}

.subtitle {
  margin: 8px 0 0;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.status-loading {
  min-height: 160px;
  margin-top: var(--space-4);
}

.status-panel {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: var(--space-2);
  padding: 40px var(--space-4);
}

.status-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  margin-bottom: var(--space-2);
  border-radius: 50%;
}

.status-icon.pending {
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
}

.status-icon.success {
  background: rgba(52, 199, 89, 0.14);
  color: #34c759;
}

.status-icon svg {
  width: 30px;
  height: 30px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.status-panel h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  color: var(--color-label);
}

.status-panel p {
  margin: 0;
  max-width: 420px;
  font-size: 14px;
  line-height: 1.6;
  color: var(--color-label-secondary);
}

.status-tip {
  font-size: 12px !important;
  color: var(--color-label-tertiary) !important;
}

.status-panel button {
  margin-top: var(--space-3);
}

.notice {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  margin-top: var(--space-4);
  padding: 12px var(--space-4);
  border-radius: 12px;
  background: rgba(255, 149, 0, 0.1);
  color: #c86a00;
  font-size: 13px;
  line-height: 1.55;
}

.notice.error {
  background: rgba(255, 59, 48, 0.08);
  color: var(--color-brand);
}

.notice svg {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  margin-top: 1px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

/* 表单 */
:deep(.el-form) {
  margin-top: var(--space-4);
}

:deep(.el-form-item) {
  margin-bottom: 18px;
}

:deep(.el-form-item__label) {
  padding-bottom: 6px;
  font-size: 13px;
  font-weight: 500;
  color: var(--color-label-secondary);
  line-height: 1.4;
}

:deep(.el-input__wrapper) {
  height: 48px;
  padding: 0 14px;
  border-radius: 12px;
  background: var(--color-bg);
  box-shadow: none;
  transition: box-shadow var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

:deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px rgba(255, 59, 48, 0.35) inset;
}

:deep(.el-input__wrapper.is-focus) {
  background: var(--color-surface);
  box-shadow: 0 0 0 2px var(--color-brand) inset;
}

.form-actions {
  display: flex;
  gap: var(--space-2);
  margin-top: var(--space-4);
}

.primary-btn,
.ghost-btn {
  height: 44px;
  padding: 0 24px;
  border: none;
  border-radius: 12px;
  font-family: inherit;
  font-size: 15px;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.primary-btn {
  background: var(--color-brand);
  color: #fff;
  font-weight: 600;
}

.primary-btn:hover:not(:disabled) {
  opacity: 0.9;
}

.primary-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.ghost-btn {
  background: var(--color-bg);
  color: var(--color-label);
}

.ghost-btn:hover {
  background: #e9e9ee;
}

@media (max-width: 768px) {
  .apply-card {
    padding: var(--space-4);
  }

  .card-head h1 {
    font-size: 24px;
  }

  .form-actions {
    flex-direction: column;
  }

  .form-actions .primary-btn,
  .form-actions .ghost-btn {
    width: 100%;
  }
}
</style>
