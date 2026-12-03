<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { resetPassword } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import AuthLayout from '@/layouts/AuthLayout.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const formRef = ref()
const loading = ref(false)
const resetToken = ref('')
const phone = ref('')

const form = reactive({
  newPassword: '',
  confirmPassword: ''
})

const validateConfirm = (rule, value, callback) => {
  if (!value) {
    callback(new Error('请再次输入新密码'))
  } else if (value !== form.newPassword) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6~20 位', trigger: 'blur' },
    { pattern: /^\S+$/, message: '密码不能包含空格', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, validator: validateConfirm, trigger: 'blur' }
  ]
}

onMounted(() => {
  const token = route.query.token
  const queryPhone = route.query.phone

  if (typeof token !== 'string' || !token) {
    ElMessage.warning('重置链接无效，请重新验证手机号')
    router.replace('/forgot-password')
    return
  }

  resetToken.value = token
  phone.value = typeof queryPhone === 'string' ? queryPhone : ''
})

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }

  loading.value = true
  try {
    await resetPassword({
      resetToken: resetToken.value,
      newPassword: form.newPassword
    })

    // 密码已变更，清掉本地登录态
    userStore.logout()
    ElMessage.success('密码重置成功，请用新密码登录')
    router.replace({
      path: '/login',
      query: phone.value ? { phone: phone.value } : {}
    })
  } catch (e) {
    // 错误提示由 request 拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthLayout title="设置新密码" subtitle="请设置 6~20 位新密码，设置后需重新登录">
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <el-form-item label="新密码" prop="newPassword">
        <el-input
          v-model="form.newPassword"
          type="password"
          show-password
          maxlength="20"
          placeholder="请输入新密码"
        />
      </el-form-item>

      <el-form-item label="确认密码" prop="confirmPassword">
        <el-input
          v-model="form.confirmPassword"
          type="password"
          show-password
          maxlength="20"
          placeholder="请再次输入新密码"
        />
      </el-form-item>

      <el-button class="auth-submit" :loading="loading" @click="handleSubmit">
        确认重置
      </el-button>
    </el-form>

    <div class="auth-footer">
      <router-link to="/forgot-password">重新验证手机号</router-link>
      <span class="auth-divider">|</span>
      <router-link to="/login">返回登录</router-link>
    </div>
  </AuthLayout>
</template>
