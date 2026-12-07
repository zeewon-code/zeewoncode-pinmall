import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

function readUser() {
  try {
    return JSON.parse(localStorage.getItem('user') || 'null')
  } catch (e) {
    return null
  }
}

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const user = ref(readUser())

  const userType = computed(() => user.value?.userType ?? 0)
  const nickname = computed(() => user.value?.nickname || '')
  const avatar = computed(() => user.value?.avatar || '')

  function setLogin(data) {
    // 后端 LoginVO 字段为 userVO；兼容旧版的 user
    const rawUser = data.userVO ?? data.user
    // 只保留前端需要的字段，避免把敏感信息写入 localStorage
    const safeUser = {
      id: rawUser?.id,
      nickname: rawUser?.nickname,
      avatar: rawUser?.avatar,
      userType: rawUser?.userType
    }
    token.value = data.token
    user.value = safeUser
    localStorage.setItem('token', data.token)
    localStorage.setItem('user', JSON.stringify(safeUser))
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('user')
  }

  function updateProfile(data) {
    user.value = { ...(user.value || {}), ...data }
    localStorage.setItem('user', JSON.stringify(user.value))
  }

  return { token, user, userType, nickname, avatar, setLogin, logout, updateProfile }
})
