<script setup>
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { useNotificationStore } from '@/stores/notification'

const router = useRouter()
const userStore = useUserStore()
const notificationStore = useNotificationStore()

const avatarText = computed(() => (userStore.nickname || '买').slice(0, 1))

onMounted(() => {
  notificationStore.fetchUnreadCount()
})

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定退出登录吗？', '提示', { type: 'warning' })
    userStore.logout()
    router.replace('/login')
  } catch (e) {
    // 用户取消
  }
}
</script>

<template>
  <div class="buyer-layout">
    <header class="header">
      <div class="header-inner">
        <router-link to="/" class="brand">
          <span class="brand-mark">拼</span>
          <span class="brand-name">拼汇商城</span>
        </router-link>

        <nav class="nav">
          <router-link to="/" class="nav-link" exact-active-class="active">首页</router-link>
          <router-link to="/seckill" class="nav-link" active-class="active">限时秒杀</router-link>
          <router-link to="/products" class="nav-link" active-class="active">全部商品</router-link>
          <router-link to="/coupons" class="nav-link" active-class="active">领券中心</router-link>
          <router-link to="/cart" class="nav-link" active-class="active">购物车</router-link>
          <router-link to="/orders" class="nav-link" active-class="active">我的订单</router-link>
          <router-link to="/groupons" class="nav-link" active-class="active">我的拼团</router-link>
          <router-link to="/messages" class="nav-link" active-class="active">
            消息
            <span v-if="notificationStore.unreadCount" class="nav-badge">
              {{ notificationStore.unreadCount > 99 ? '99+' : notificationStore.unreadCount }}
            </span>
          </router-link>
        </nav>

        <div class="user">
          <router-link to="/profile" class="user-link">
            <span class="avatar">{{ avatarText }}</span>
            <span class="nickname">{{ userStore.nickname || '买家' }}</span>
          </router-link>
          <el-button link class="logout" @click="handleLogout">退出登录</el-button>
        </div>
      </div>
    </header>

    <main class="main">
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.buyer-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #fff4f1 0, #f5f7fa 260px);
}

.header {
  position: sticky;
  top: 0;
  z-index: 100;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid #f0f0f0;
}

.header-inner {
  max-width: 1200px;
  margin: 0 auto;
  height: 64px;
  padding: 0 24px;
  display: flex;
  align-items: center;
  gap: 32px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
}

.brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 17px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 14px rgba(224, 46, 36, 0.28);
}

.brand-name {
  font-size: 18px;
  font-weight: 700;
  color: #222;
  letter-spacing: 0.3px;
}

.nav {
  flex: 1;
  display: flex;
  gap: 6px;
}

.nav-link {
  position: relative;
  padding: 8px 16px;
  border-radius: 999px;
  font-size: 14px;
  color: #555;
  transition: all 0.2s;
}

.nav-badge {
  position: absolute;
  top: 0;
  right: 2px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 999px;
  background: #e02e24;
  color: #fff;
  font-size: 10px;
  line-height: 16px;
  text-align: center;
  font-weight: 600;
}

.nav-link:hover {
  color: #e02e24;
  background: #fff1f0;
}

.nav-link.active {
  color: #e02e24;
  background: #fff1f0;
  font-weight: 600;
}

.user {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-link {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-link:hover .nickname {
  color: #e02e24;
}

.avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: linear-gradient(135deg, #ffb199, #e02e24);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.nickname {
  color: #333;
  font-size: 14px;
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logout {
  color: #999;
  font-size: 13px;
}

.logout:hover {
  color: #e02e24;
}

.main {
  flex: 1;
  width: 100%;
  max-width: 1200px;
  margin: 0 auto;
  padding: 20px 24px 56px;
}

@media (max-width: 768px) {
  .header-inner {
    gap: 12px;
    padding: 0 16px;
  }

  .brand-name {
    display: none;
  }

  .nav {
    gap: 2px;
  }

  .nickname {
    display: none;
  }

  .main {
    padding: 16px 16px 40px;
  }
}
</style>
