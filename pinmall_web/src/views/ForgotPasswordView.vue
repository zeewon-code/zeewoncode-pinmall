<script setup>
import { onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { sendResetCode, verifyResetCode } from '@/api/auth'
import AuthLayout from '@/layouts/AuthLayout.vue'

const router = useRouter()

const formRef = ref()
const loading = ref(false)
const sending = ref(false)
const countdown = ref(0)
let timer = null

const form = reactive({
  phone: '',
  code: ''
})

const rules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { pattern: /^\d{6}$/, message: '验证码为 6 位数字', trigger: 'blur' }
  ]
}

function startCountdown(seconds = 60) {
  countdown.value = seconds
  if (timer) {
    clearInterval(timer)
  }
  timer = setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0) {
      clearInterval(timer)
      timer = null
    }
  }, 1000)
}

async function handleSendCode() {
  const valid = await formRef.value.validateField('phone').catch(() => false)
  if (!valid) {
    return
  }

  sending.value = true
  try {
    const code = await sendResetCode(form.phone)
    if (code) {
      // demo 环境后端直接返回验证码，自动填入方便测试
      form.code = code
      ElMessage.success(`验证码已获取：${code}`)
    } else {
      ElMessage.success('验证码已发送，请查收短信')
    }
    startCountdown()
  } catch (e) {
    // 错误提示由 request 拦截器统一处理
  } finally {
    sending.value = false
  }
}

async function handleNext() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }

  loading.value = true
  try {
    const data = await verifyResetCode({
      phone: form.phone,
      code: form.code
    })
    if (!data?.resetToken) {
      ElMessage.error('验证失败，请重新获取验证码')
      return
    }
    router.push({
      path: '/reset-password',
      query: { token: data.resetToken, phone: form.phone }
    })
  } catch (e) {
    // 错误提示由 request 拦截器统一处理
  } finally {
    loading.value = false
  }
}

onBeforeUnmount(() => {
  if (timer) {
    clearInterval(timer)
  }
})
</script>

<template>
  <AuthLayout title="找回密码" subtitle="验证手机号后即可设置新密码">
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <el-form-item label="手机号" prop="phone">
        <el-input v-model="form.phone" maxlength="11" placeholder="请输入注册手机号" />
      </el-form-item>

      <el-form-item label="验证码" prop="code">
        <div class="code-row">
          <el-input v-model="form.code" maxlength="6" placeholder="请输入 6 位验证码" />
          <el-button
            class="code-btn"
            :disabled="countdown > 0"
            :loading="sending"
            @click="handleSendCode"
          >
            {{ countdown > 0 ? `${countdown}s 后重试` : '获取验证码' }}
          </el-button>
        </div>
      </el-form-item>

      <el-button class="auth-submit" :loading="loading" @click="handleNext">
        下一步
      </el-button>
    </el-form>

    <div class="auth-footer">
      <router-link to="/login">返回登录</router-link>
      <span class="auth-divider">|</span>
      <span>还没有账号？<router-link to="/register">去注册</router-link></span>
    </div>
  </AuthLayout>
</template>

<style scoped>
.code-row {
  display: flex;
  gap: 10px;
  width: 100%;
}

.code-row .el-input {
  flex: 1;
}

.code-btn {
  width: 120px;
  height: 48px;
  border: none;
  border-radius: 12px;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-weight: 600;
}

.code-btn:hover:not(.is-disabled) {
  background: rgba(255, 59, 48, 0.18);
  color: var(--color-brand);
}

.code-btn.is-disabled {
  background: var(--color-bg);
  color: var(--color-label-tertiary);
}
</style>
