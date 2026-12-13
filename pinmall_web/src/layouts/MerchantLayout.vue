<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { useNotificationStore } from '@/stores/notification'
import { getMyShop } from '@/api/merchant/merchant'

const router = useRouter()
const userStore = useUserStore()
const notificationStore = useNotificationStore()

const shop = ref(null)

const shopName = computed(() => shop.value?.shopName || '商家中心')
const shopStatus = computed(() => shop.value?.status ?? null)
const avatarText = computed(() => (userStore.nickname || '商').slice(0, 1))

async function loadShop() {
  try {
    shop.value = await getMyShop()
  } catch (e) {
    shop.value = null
  }
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定退出登录吗？', '提示', { type: 'warning' })
    userStore.logout()
    router.replace('/login')
  } catch (e) {
    // 用户取消
  }
}

onMounted(() => {
  loadShop()
  notificationStore.fetchUnreadCount()
})
</script>

<template>
  <div class="merchant-layout">
    <aside class="sidebar">
      <div class="brand">
        <span class="brand-mark">拼</span>
        <span class="brand-name">商家中心</span>
      </div>

      <div class="shop-card">
        <span class="shop-name">{{ shopName }}</span>
        <span
          v-if="shopStatus !== null"
          class="shop-status"
          :class="{ on: shopStatus === 1 }"
        >
          {{ shopStatus === 1 ? '营业中' : '已打烊' }}
        </span>
      </div>

      <nav class="menu">
        <router-link to="/merchant" class="menu-item" exact-active-class="active">
          工作台
        </router-link>
        <router-link to="/merchant/orders" class="menu-item" active-class="active">
          订单管理
        </router-link>
        <router-link to="/merchant/products" class="menu-item" active-class="active">
          商品管理
        </router-link>
        <router-link to="/merchant/refunds" class="menu-item" active-class="active">
          退款管理
        </router-link>
        <router-link to="/merchant/groupons" class="menu-item" active-class="active">
          拼团管理
        </router-link>
        <router-link to="/merchant/seckills" class="menu-item" active-class="active">
          秒杀管理
        </router-link>
        <router-link to="/merchant/reviews" class="menu-item" active-class="active">
          评价管理
        </router-link>
        <router-link to="/merchant/messages" class="menu-item" active-class="active">
          消息通知
          <span v-if="notificationStore.unreadCount" class="menu-badge">
            {{ notificationStore.unreadCount > 99 ? '99+' : notificationStore.unreadCount }}
          </span>
        </router-link>
        <router-link to="/merchant/shop" class="menu-item" active-class="active">
          店铺信息
        </router-link>
      </nav>

      <div class="sidebar-foot">
        <div class="user">
          <span class="avatar">{{ avatarText }}</span>
          <span class="nickname">{{ userStore.nickname || '商家' }}</span>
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
.merchant-layout {
  display: flex;
  min-height: 100vh;
  background: #f5f7fa;
}

.sidebar {
  position: sticky;
  top: 0;
  width: 220px;
  height: 100vh;
  flex-shrink: 0;
  padding: 22px 14px 18px;
  display: flex;
  flex-direction: column;
  gap: 18px;
  background: linear-gradient(180deg, #1d2129 0%, #161a20 100%);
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
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 17px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 16px rgba(224, 46, 36, 0.35);
}

.brand-name {
  font-size: 17px;
  font-weight: 600;
  color: #fff;
  letter-spacing: 0.5px;
}

.shop-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 12px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.06);
}

.shop-name {
  font-size: 13px;
  color: #e8eaee;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.shop-status {
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  color: #b9bec8;
  font-size: 11px;
}

.shop-status.on {
  background: rgba(78, 203, 139, 0.18);
  color: #5fd79c;
}

.menu {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.menu-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 11px 14px;
  border-radius: 8px;
  color: #a8adb8;
  font-size: 14px;
  transition: all 0.2s;
}

.menu-badge {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: #e02e24;
  color: #fff;
  font-size: 11px;
  line-height: 18px;
  text-align: center;
  font-weight: 600;
}

.menu-item:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.07);
}

.menu-item.active {
  color: #ff9289;
  background: rgba(224, 46, 36, 0.16);
  box-shadow: inset 3px 0 0 #e02e24;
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
  gap: 9px;
}

.avatar {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border-radius: 50%;
  background: linear-gradient(135deg, #ffb199, #e02e24);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.nickname {
  font-size: 13px;
  color: #dfe2e8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logout {
  align-self: flex-start;
  padding: 0;
  border: none;
  background: none;
  color: #8c919b;
  font-size: 12px;
  cursor: pointer;
  transition: color 0.2s;
}

.logout:hover {
  color: #ff9289;
}

.main {
  flex: 1;
  min-width: 0;
  padding: 24px 28px 48px;
}

@media (max-width: 900px) {
  .merchant-layout {
    flex-direction: column;
  }

  .sidebar {
    position: static;
    width: 100%;
    height: auto;
    flex-direction: row;
    align-items: center;
    padding: 12px 16px;
    gap: 14px;
  }

  .shop-card {
    display: none;
  }

  .menu {
    flex: 1;
    flex-direction: row;
    overflow-x: auto;
  }

  .menu-item {
    padding: 8px 12px;
    white-space: nowrap;
  }

  .menu-item.active {
    box-shadow: none;
  }

  .sidebar-foot {
    margin-top: 0;
    padding: 0;
    border-top: none;
    flex-direction: row;
    align-items: center;
    gap: 12px;
  }

  .nickname {
    display: none;
  }

  .main {
    padding: 16px 16px 40px;
  }
}
</style>
