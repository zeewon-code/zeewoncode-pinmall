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
      <router-view v-slot="{ Component }">
        <transition name="page" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
  </div>
</template>

<style scoped>
.merchant-layout {
  display: flex;
  min-height: 100vh;
  background: var(--color-bg);
}

.sidebar {
  position: sticky;
  top: 0;
  width: 224px;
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
  font-size: 17px;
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

.shop-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  padding: var(--space-3);
  border-radius: 12px;
  background: var(--color-bg);
}

.shop-name {
  font-size: 13px;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.shop-status {
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: var(--radius-pill);
  background: var(--color-surface);
  color: var(--color-label-secondary);
  font-size: 11px;
}

.shop-status.on {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.menu {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.menu-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  height: 40px;
  padding: 0 var(--space-3);
  border-radius: 10px;
  color: var(--color-label-secondary);
  font-size: 14px;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out);
}

.menu-badge {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  line-height: 18px;
  text-align: center;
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
  gap: 9px;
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
    padding: var(--space-3) var(--space-4);
    gap: var(--space-3);
    border-right: none;
    border-bottom: 1px solid var(--color-separator);
  }

  .shop-card {
    display: none;
  }

  .menu {
    flex: 1;
    flex-direction: row;
    overflow-x: auto;
    scrollbar-width: none;
  }

  .menu::-webkit-scrollbar {
    display: none;
  }

  .menu-item {
    height: 36px;
    padding: 0 var(--space-3);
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

  .nickname {
    display: none;
  }

  .main {
    padding: var(--space-4) var(--space-4) 40px;
  }
}
</style>
