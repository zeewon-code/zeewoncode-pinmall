<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { homePath } from '@/utils/role'
import AuthLayout from '@/layouts/AuthLayout.vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref()
const loading = ref(false)
const form = reactive({
  phone: '',
  password: ''
})

const rules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1\d{10}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6~20 位', trigger: 'blur' }
  ]
}

onMounted(() => {
  const phone = route.query.phone
  if (typeof phone === 'string') {
    form.phone = phone
  }
})

async function handleLogin() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }

  loading.value = true
  try {
    const data = await login(form)
    const user = data?.userVO ?? data?.user
    if (!data?.token || !user) {
      ElMessage.error('登录失败，请稍后重试')
      return
    }

    userStore.setLogin(data)
    ElMessage.success('登录成功')

    const redirect = route.query.redirect
    if (typeof redirect === 'string' && redirect) {
      router.replace(redirect)
    } else {
      router.replace(homePath(user.userType))
    }
  } catch (e) {
    // 错误提示已由 request 拦截器统一处理，这里只负责结束 loading
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthLayout title="欢迎回来" subtitle="登录后按角色进入对应工作台">
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      @keyup.enter="handleLogin"
    >
      <el-form-item label="手机号" prop="phone">
        <el-input v-model="form.phone" maxlength="11" placeholder="请输入手机号" />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          type="password"
          show-password
          placeholder="请输入密码"
        />
      </el-form-item>
      <el-button class="auth-submit" :loading="loading" @click="handleLogin">
        登 录
      </el-button>
    </el-form>

    <p class="auth-hint">买家 / 商家 / 管理员共用此入口，登录后按角色跳转</p>
    <div class="auth-footer">
      <router-link to="/forgot-password">忘记密码？</router-link>
      <span class="auth-divider">|</span>
      <span>还没有账号？<router-link to="/register">立即注册</router-link></span>
    </div>
  </AuthLayout>
</template>
