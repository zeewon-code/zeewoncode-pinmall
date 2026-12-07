<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { applyShop } from '@/api/merchant/merchant'
import ImageUploader from '@/components/ImageUploader.vue'

const router = useRouter()
const userStore = useUserStore()

const formRef = ref()
const submitting = ref(false)
const form = reactive({
  shopName: '',
  logo: ''
})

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

async function submitApply() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const result = await applyShop({
      shopName: form.shopName.trim(),
      logo: form.logo
    })
    // 后端已将用户身份升级为商家，这里同步前端身份以便直接进入商家端
    userStore.updateProfile({ userType: 2 })
    await ElMessageBox.alert(
      `店铺「${result?.shopName || form.shopName.trim()}」已创建，你现在可以进入商家中心发布商品了。`,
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
    submitting.value = false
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
          <p class="subtitle">创建店铺后即可在商家中心发布商品、处理订单</p>
        </div>
        <router-link to="/profile" class="back-link">← 返回个人中心</router-link>
      </div>

      <el-alert
        title="开店后账号身份将升级为商家，买家端入口会切换为商家中心，请确认后再提交。"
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
              提交申请
            </el-button>
            <el-button round @click="handleCancel">取消</el-button>
          </div>
        </el-form-item>
      </el-form>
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

@media (max-width: 768px) {
  .apply-card {
    padding: 20px;
  }

  .card-head {
    flex-direction: column;
  }
}
</style>
