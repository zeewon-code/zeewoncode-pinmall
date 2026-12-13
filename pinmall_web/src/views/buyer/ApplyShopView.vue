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
    <div class="panel apply-card">
      <div class="card-head">
        <div>
          <h1>申请开店</h1>
          <p class="subtitle">提交申请后由平台管理员审核，审核通过即可开店</p>
        </div>
        <router-link to="/profile" class="back-link">← 返回个人中心</router-link>
      </div>

      <div v-if="statusLoading" v-loading="true" class="status-loading" />

      <template v-else>
        <div v-if="isPending" class="status-panel pending">
          <div class="status-icon">⏳</div>
          <h2>申请审核中</h2>
          <p>店铺「{{ applyStatus.shopName }}」的开店申请已提交，请等待平台管理员审核。</p>
          <p class="status-tip">审核结果会通过消息中心通知你，请耐心等待。</p>
          <el-button round @click="handleCancel">返回个人中心</el-button>
        </div>

        <div v-else-if="isApproved" class="status-panel approved">
          <div class="status-icon">✓</div>
          <h2>审核已通过</h2>
          <p>店铺「{{ applyStatus.shopName }}」已通过审核，点击下方按钮即可正式开店。</p>
          <el-button type="danger" round :loading="activating" @click="handleActivate">
            立即开店
          </el-button>
        </div>

        <div v-else-if="isActivated" class="status-panel approved">
          <div class="status-icon">✓</div>
          <h2>店铺已开通</h2>
          <p>店铺「{{ applyStatus.shopName }}」正在营业中。</p>
          <el-button type="danger" round @click="router.replace('/merchant')">
            进入商家中心
          </el-button>
        </div>

        <template v-else>
          <el-alert
            v-if="isRejected"
            :title="`上次申请未通过：${applyStatus.auditRemark || '资料不符合要求'}`"
            type="error"
            :closable="false"
            show-icon
            class="tip-alert"
          />
          <el-alert
            v-else
            title="提交申请后账号仍保持买家身份，管理员审核通过后需要你再次确认开店。"
            type="warning"
            :closable="false"
            show-icon
            class="tip-alert"
          />

          <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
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
            <el-form-item>
              <div class="form-actions">
                <el-button type="danger" round :loading="submitting" @click="submitApply">
                  {{ isRejected ? '重新提交申请' : '提交申请' }}
                </el-button>
                <el-button round @click="handleCancel">取消</el-button>
              </div>
            </el-form-item>
          </el-form>
        </template>
      </template>
    </div>
  </div>
</template>

<style scoped>
.apply-shop-page {
  width: 100%;
  max-width: 620px;
  margin: 0 auto;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.apply-card {
  padding: 28px 30px;
}

.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.card-head h1 {
  margin: 0;
  font-size: 22px;
  color: #222;
}

.subtitle {
  margin: 8px 0 0;
  font-size: 13px;
  color: #999;
}

.back-link {
  flex-shrink: 0;
  font-size: 13px;
  color: #e02e24;
}

.tip-alert {
  margin-bottom: 22px;
}

.form-actions {
  display: flex;
  gap: 10px;
}

.status-loading {
  min-height: 180px;
}

.status-panel {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 18px 10px 10px;
}

.status-icon {
  width: 54px;
  height: 54px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  color: #fff;
  background: linear-gradient(135deg, #ffb347, #e02e24);
  margin-bottom: 14px;
}

.status-panel.approved .status-icon {
  background: linear-gradient(135deg, #4ecb8b, #1f9d63);
}

.status-panel h2 {
  margin: 0 0 10px;
  font-size: 20px;
  color: #222;
}

.status-panel p {
  margin: 0 0 10px;
  font-size: 14px;
  color: #666;
  line-height: 1.7;
}

.status-tip {
  font-size: 12px !important;
  color: #a8abb2 !important;
  margin-bottom: 18px !important;
}

.status-panel .el-button {
  margin-top: 8px;
}

@media (max-width: 768px) {
  .apply-card {
    padding: 20px;
  }

  .card-head {
    flex-direction: column;
  }
}
</style>
