<script setup>
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { useNotificationStore } from '@/stores/notification'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const notificationStore = useNotificationStore()

const avatarText = computed(() => (userStore.nickname || '买').slice(0, 1))

const navItems = [
  { to: '/', label: '首页' },
  { to: '/seckill', label: '限时秒杀' },
  { to: '/products', label: '全部商品' },
  { to: '/coupons', label: '领券中心' },
  { to: '/cart', label: '购物车' },
  { to: '/orders', label: '我的订单' },
  { to: '/groupons', label: '我的拼团' },
  { to: '/messages', label: '消息' }
]

function isActive(item) {
  if (item.to === '/') return route.path === '/'
  return route.path === item.to || route.path.startsWith(`${item.to}/`)
}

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
    <header class="navbar">
      <div class="navbar-inner">
        <router-link to="/" class="brand" aria-label="拼汇商城首页">
          <span class="brand-mark" aria-hidden="true">拼</span>
          <span class="brand-name">拼汇商城</span>
        </router-link>

        <nav class="nav" aria-label="主导航">
          <router-link
            v-for="item in navItems"
            :key="item.to"
            :to="item.to"
            class="nav-link"
            :class="{ active: isActive(item) }"
          >
            {{ item.label }}
            <span
              v-if="item.to === '/messages' && notificationStore.unreadCount"
              class="nav-badge"
            >
              {{ notificationStore.unreadCount > 99 ? '99+' : notificationStore.unreadCount }}
            </span>
          </router-link>
        </nav>

        <div class="user">
          <router-link to="/profile" class="user-link" aria-label="个人中心">
            <span class="avatar">{{ avatarText }}</span>
            <span class="nickname">{{ userStore.nickname || '买家' }}</span>
          </router-link>
          <el-button link class="logout" @click="handleLogout">退出登录</el-button>
        </div>
      </div>
    </header>

    <main class="main">
      <router-view v-slot="{ Component }">
        <transition name="page" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
  </div>
</template>

<style scoped>
.buyer-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--color-bg);
}

.navbar {
  position: sticky;
  top: 0;
  z-index: 100;
  padding-top: env(safe-area-inset-top);
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: saturate(180%) blur(20px);
  -webkit-backdrop-filter: saturate(180%) blur(20px);
  border-bottom: 1px solid var(--color-separator);
}

.navbar-inner {
  max-width: 1200px;
  margin: 0 auto;
  height: 56px;
  padding: 0 var(--space-5);
  display: flex;
  align-items: center;
  gap: var(--space-5);
}

.brand {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-height: var(--touch-target);
}

.brand-mark {
  width: 32px;
  height: 32px;
  border-radius: var(--radius-control);
  background: var(--color-brand);
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.brand-name {
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.2px;
  color: var(--color-label);
}

.nav {
  flex: 1;
  display: flex;
  align-items: center;
  gap: var(--space-1);
}

.nav-link {
  position: relative;
  display: inline-flex;
  align-items: center;
  height: 38px;
  padding: 0 var(--space-3);
  border-radius: var(--radius-pill);
  font-size: 15px;
  color: var(--color-label-secondary);
  white-space: nowrap;
  transition: color var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.nav-link:hover {
  color: var(--color-label);
  background: rgba(120, 120, 128, 0.08);
}

.nav-link.active {
  color: var(--color-brand);
  background: var(--color-brand-tint);
  font-weight: 600;
}

.nav-badge {
  position: absolute;
  top: 2px;
  right: 2px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  color: #fff;
  font-size: 10px;
  font-weight: 600;
  line-height: 16px;
  text-align: center;
}

.user {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.user-link {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-height: var(--touch-target);
  padding: 0 var(--space-1);
  border-radius: var(--radius-pill);
  transition: opacity var(--motion-fast) var(--ease-out);
}

.user-link:hover {
  opacity: 0.7;
}

.avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-size: 14px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.nickname {
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 15px;
  color: var(--color-label);
}

.logout {
  color: var(--color-label-secondary);
  font-size: 14px;
  transition: color var(--motion-fast) var(--ease-out);
}

.logout:hover {
  color: var(--color-brand);
}

.main {
  flex: 1;
  width: 100%;
  max-width: 1200px;
  margin: 0 auto;
  padding: var(--space-5) var(--space-5)
    calc(var(--space-6) + env(safe-area-inset-bottom));
}

/* 触屏设备补齐 44px 触控目标 */
@media (pointer: coarse) {
  .nav-link {
    height: var(--touch-target);
    padding: 0 var(--space-4);
  }
}

@media (max-width: 768px) {
  .navbar-inner {
    flex-wrap: wrap;
    height: auto;
    padding: var(--space-1) var(--space-4) var(--space-2);
    gap: var(--space-1);
  }

  .nav {
    order: 3;
    flex: 0 0 100%;
    overflow-x: auto;
    scrollbar-width: none;
    -webkit-overflow-scrolling: touch;
  }

  .nav::-webkit-scrollbar {
    display: none;
  }

  .nav-link {
    height: 36px;
    padding: 0 var(--space-3);
  }

  .user {
    margin-left: auto;
  }

  .brand-name,
  .nickname {
    display: none;
  }

  .main {
    padding: var(--space-4) var(--space-4)
      calc(var(--space-5) + env(safe-area-inset-bottom));
  }
}
</style>
