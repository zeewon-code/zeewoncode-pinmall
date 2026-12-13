<script setup>
import { onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { register, sendRegisterCode } from '@/api/auth'
import AuthLayout from '@/layouts/AuthLayout.vue'

const router = useRouter()

const formRef = ref()
const loading = ref(false)
const sending = ref(false)
const countdown = ref(0)
let timer = null

const form = reactive({
  phone: '',
  code: '',
  nickname: '',
  password: '',
  confirmPassword: ''
})

const validateConfirm = (rule, value, callback) => {
  if (!value) {
    callback(new Error('请再次输入密码'))
  } else if (value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { pattern: /^\d{6}$/, message: '验证码为 6 位数字', trigger: 'blur' }
  ],
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 1, max: 10, message: '昵称长度为 1~10 位', trigger: 'blur' },
    { pattern: /^\S+$/, message: '昵称不能包含空格', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6~20 位', trigger: 'blur' },
    { pattern: /^\S+$/, message: '密码不能包含空格', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, validator: validateConfirm, trigger: 'blur' }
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
    const code = await sendRegisterCode(form.phone)
    // demo 环境后端直接返回验证码，自动填入方便测试
    form.code = code || ''
    ElMessage.success(`验证码已获取：${code}`)
    startCountdown()
  } catch (e) {
    // 错误提示由 request 拦截器统一处理
  } finally {
    sending.value = false
  }
}

async function handleRegister() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }

  loading.value = true
  try {
    await register({
      phone: form.phone,
      password: form.password,
      nickname: form.nickname,
      code: form.code
    })
    ElMessage.success('注册成功，请登录')
    router.replace({ path: '/login', query: { phone: form.phone } })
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
  <AuthLayout title="创建账号" subtitle="注册后即可开始购物，开启拼团好物之旅">
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <el-form-item label="手机号" prop="phone">
        <el-input v-model="form.phone" maxlength="11" placeholder="请输入手机号" />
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

      <el-form-item label="昵称" prop="nickname">
        <el-input v-model="form.nickname" maxlength="10" placeholder="请输入昵称" />
      </el-form-item>

      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          type="password"
          show-password
          maxlength="20"
          placeholder="6~20 位密码"
        />
      </el-form-item>

      <el-form-item label="确认密码" prop="confirmPassword">
        <el-input
          v-model="form.confirmPassword"
          type="password"
          show-password
          maxlength="20"
          placeholder="请再次输入密码"
        />
      </el-form-item>

      <el-button class="auth-submit" :loading="loading" @click="handleRegister">
        注 册
      </el-button>
    </el-form>

    <div class="auth-footer">
      <span>已有账号？<router-link to="/login">去登录</router-link></span>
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
