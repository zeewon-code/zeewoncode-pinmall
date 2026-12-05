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
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.admin-layout {
  display: flex;
  min-height: 100vh;
  background: #f5f7fa;
}

.sidebar {
  position: sticky;
  top: 0;
  width: 210px;
  height: 100vh;
  flex-shrink: 0;
  padding: 22px 14px 18px;
  display: flex;
  flex-direction: column;
  gap: 20px;
  background: linear-gradient(180deg, #1b2432 0%, #141b26 100%);
  color: #cfd3dc;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 6px;
}

.brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #5b9dff, #2f6fed);
  color: #fff;
  font-size: 16px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 16px rgba(47, 111, 237, 0.35);
}

.brand-name {
  font-size: 17px;
  font-weight: 600;
  color: #fff;
  letter-spacing: 0.5px;
}

.menu {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.menu-item {
  padding: 11px 14px;
  border-radius: 8px;
  color: #a8adb8;
  font-size: 14px;
  transition: all 0.2s;
}

.menu-item:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.07);
}

.menu-item.active {
  color: #9cc2ff;
  background: rgba(47, 111, 237, 0.18);
  box-shadow: inset 3px 0 0 #2f6fed;
  font-weight: 500;
}

.sidebar-foot {
  margin-top: auto;
  padding: 12px 6px 0;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.user {
  display: flex;
  align-items: center;
  gap: 10px;
}

.avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: linear-gradient(135deg, #7fb1ff, #2f6fed);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.nickname {
  font-size: 13px;
  color: #e8eaee;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logout {
  align-self: flex-start;
  padding: 6px 12px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 999px;
  background: transparent;
  color: #b9bec8;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
}

.logout:hover {
  color: #ff9289;
  border-color: rgba(224, 46, 36, 0.5);
}

.main {
  flex: 1;
  min-width: 0;
  padding: 24px 28px 48px;
}

@media (max-width: 768px) {
  .admin-layout {
    flex-direction: column;
  }

  .sidebar {
    position: static;
    width: 100%;
    height: auto;
    padding: 14px;
    gap: 12px;
  }

  .menu {
    flex-direction: row;
    flex-wrap: wrap;
  }

  .main {
    padding: 16px 14px 40px;
  }
}
</style>
