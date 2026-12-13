<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const avatarText = computed(() => (userStore.nickname || '管').slice(0, 1))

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
  <div class="admin-layout">
    <aside class="sidebar">
      <div class="brand">
        <span class="brand-mark">管</span>
        <span class="brand-name">平台管理</span>
      </div>

      <nav class="menu">
        <router-link to="/admin" class="menu-item" exact-active-class="active">
          平台看板
        </router-link>
        <router-link to="/admin/users" class="menu-item" active-class="active">
          用户管理
        </router-link>
        <router-link to="/admin/merchants" class="menu-item" active-class="active">
          店铺管理
        </router-link>
        <router-link to="/admin/categories" class="menu-item" active-class="active">
          分类管理
        </router-link>
        <router-link to="/admin/spus" class="menu-item" active-class="active">
          商品监督
        </router-link>
        <router-link to="/admin/orders" class="menu-item" active-class="active">
          订单监管
        </router-link>
        <router-link to="/admin/groupons" class="menu-item" active-class="active">
          拼团监控
        </router-link>
        <router-link to="/admin/coupons" class="menu-item" active-class="active">
          优惠券管理
        </router-link>
        <router-link to="/admin/seckills" class="menu-item" active-class="active">
          秒杀看板
        </router-link>
        <router-link to="/admin/reviews" class="menu-item" active-class="active">
          评价监管
        </router-link>
      </nav>

      <div class="sidebar-foot">
        <div class="user">
          <span class="avatar">{{ avatarText }}</span>
          <span class="nickname">{{ userStore.nickname || '管理员' }}</span>
        </div>
        <button type="button" class="logout" @click="handleLogout">退出登录</button>
      </div>
    </aside>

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
.admin-layout {
  display: flex;
  min-height: 100vh;
  background: var(--color-bg);
}

.sidebar {
  position: sticky;
  top: 0;
  width: 216px;
  height: 100vh;
  flex-shrink: 0;
  padding: var(--space-5) var(--space-3) var(--space-4);
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  background: var(--color-surface);
  border-right: 1px solid var(--color-separator);
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 var(--space-1);
}

.brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: var(--color-brand);
  color: #fff;
  font-size: 16px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.brand-name {
  font-size: 17px;
  font-weight: 600;
  color: var(--color-label);
  letter-spacing: 0.3px;
}

.menu {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.menu-item {
  display: flex;
  align-items: center;
  height: 40px;
  padding: 0 var(--space-3);
  border-radius: 10px;
  color: var(--color-label-secondary);
  font-size: 14px;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out);
}

.menu-item:hover {
  color: var(--color-label);
  background: var(--color-bg);
}

.menu-item.active {
  color: var(--color-brand);
  background: var(--color-brand-tint);
  font-weight: 600;
}

.sidebar-foot {
  margin-top: auto;
  padding: var(--space-3) var(--space-1) 0;
  border-top: 1px solid var(--color-separator);
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.user {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.avatar {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-size: 13px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.nickname {
  font-size: 13px;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logout {
  align-self: flex-start;
  height: 30px;
  padding: 0 12px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 12px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out);
}

.logout:hover {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.main {
  flex: 1;
  min-width: 0;
  padding: var(--space-5) var(--space-6) 48px;
}

@media (max-width: 768px) {
  .admin-layout {
    flex-direction: column;
  }

  .sidebar {
    position: static;
    width: 100%;
    height: auto;
    padding: var(--space-3) var(--space-4);
    gap: var(--space-3);
    border-right: none;
    border-bottom: 1px solid var(--color-separator);
  }

  .menu {
    flex-direction: row;
    overflow-x: auto;
    scrollbar-width: none;
  }

  .menu::-webkit-scrollbar {
    display: none;
  }

  .menu-item {
    height: 36px;
    white-space: nowrap;
  }

  .sidebar-foot {
    margin-top: 0;
    padding: 0;
    border-top: none;
    flex-direction: row;
    align-items: center;
    gap: var(--space-3);
  }

  .main {
    padding: var(--space-4) var(--space-4) 40px;
  }
}
</style>
