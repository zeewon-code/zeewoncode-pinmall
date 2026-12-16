import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { homePath } from '@/utils/role'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/RegisterView.vue'),
    meta: { public: true }
  },
  {
    path: '/forgot-password',
    name: 'forgot-password',
    component: () => import('@/views/ForgotPasswordView.vue'),
    meta: { public: true }
  },
  {
    path: '/reset-password',
    name: 'reset-password',
    component: () => import('@/views/ResetPasswordView.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    component: () => import('@/layouts/BuyerLayout.vue'),
    meta: { roles: [1] },
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('@/views/buyer/HomeView.vue')
      },
      {
        path: 'seckill',
        name: 'seckill',
        component: () => import('@/views/buyer/SeckillView.vue')
      },
      {
        path: 'products',
        name: 'products',
        component: () => import('@/views/buyer/ProductListView.vue')
      },
      {
        path: 'shops',
        name: 'shop-list',
        component: () => import('@/views/buyer/ShopListView.vue')
      },
      {
        path: 'shops/:id',
        name: 'shop-home',
        component: () => import('@/views/buyer/ShopHomeView.vue')
      },
      {
        path: 'spu/:id',
        name: 'product-detail',
        component: () => import('@/views/buyer/ProductDetailView.vue')
      },
      {
        path: 'cart',
        name: 'cart',
        component: () => import('@/views/buyer/CartView.vue')
      },
      {
        path: 'checkout',
        name: 'checkout',
        component: () => import('@/views/buyer/CheckoutView.vue')
      },
      {
        path: 'orders',
        name: 'orders',
        component: () => import('@/views/buyer/OrderListView.vue')
      },
      {
        path: 'orders/refunds',
        name: 'refunds',
        component: () => import('@/views/buyer/RefundListView.vue')
      },
      {
        path: 'orders/unreviewed',
        name: 'unreviewed',
        component: () => import('@/views/buyer/ReviewPendingView.vue')
      },
      {
        path: 'my-reviews',
        name: 'my-reviews',
        component: () => import('@/views/buyer/MyReviewsView.vue')
      },
      {
        path: 'apply-shop',
        name: 'apply-shop',
        component: () => import('@/views/buyer/ApplyShopView.vue')
      },
      {
        path: 'orders/:id',
        name: 'order-detail',
        component: () => import('@/views/buyer/OrderDetailView.vue')
      },
      {
        path: 'orders/:id/logistics',
        name: 'order-logistics',
        component: () => import('@/views/buyer/LogisticsView.vue')
      },
      {
        path: 'messages',
        name: 'messages',
        component: () => import('@/views/buyer/MessageCenterView.vue')
      },
      {
        path: 'addresses',
        name: 'addresses',
        component: () => import('@/views/buyer/AddressListView.vue')
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/buyer/ProfileView.vue')
      },
      {
        path: 'coupons',
        name: 'coupons',
        component: () => import('@/views/buyer/CouponCenterView.vue')
      },
      {
        path: 'my-coupons',
        name: 'my-coupons',
        component: () => import('@/views/buyer/MyCouponsView.vue')
      },
      {
        path: 'groupons',
        name: 'my-groupons',
        component: () => import('@/views/buyer/MyGrouponsView.vue')
      },
      {
        path: 'favorites',
        name: 'favorites',
        component: () => import('@/views/buyer/FavoriteListView.vue')
      }
    ]
  },
  {
    path: '/merchant',
    component: () => import('@/layouts/MerchantLayout.vue'),
    meta: { roles: [2] },
    children: [
      {
        path: '',
        name: 'merchant-home',
        component: () => import('@/views/merchant/HomeView.vue')
      },
      {
        path: 'orders',
        name: 'merchant-orders',
        component: () => import('@/views/merchant/OrderView.vue')
      },
      {
        path: 'products',
        name: 'merchant-products',
        component: () => import('@/views/merchant/ProductView.vue')
      },
      {
        path: 'refunds',
        name: 'merchant-refunds',
        component: () => import('@/views/merchant/RefundView.vue')
      },
      {
        path: 'groupons',
        name: 'merchant-groupons',
        component: () => import('@/views/merchant/GrouponView.vue')
      },
      {
        path: 'seckills',
        name: 'merchant-seckills',
        component: () => import('@/views/merchant/SeckillView.vue')
      },
      {
        path: 'reviews',
        name: 'merchant-reviews',
        component: () => import('@/views/merchant/ReviewView.vue')
      },
      {
        path: 'messages',
        name: 'merchant-messages',
        component: () => import('@/views/merchant/MessageCenterView.vue')
      },
      {
        path: 'shop',
        name: 'merchant-shop',
        component: () => import('@/views/merchant/ShopView.vue')
      }
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { roles: [9] },
    children: [
      {
        path: '',
        name: 'admin-home',
        component: () => import('@/views/admin/HomeView.vue')
      },
      {
        path: 'users',
        name: 'admin-users',
        component: () => import('@/views/admin/UserView.vue')
      },
      {
        path: 'merchants',
        name: 'admin-merchants',
        component: () => import('@/views/admin/MerchantView.vue')
      },
      {
        path: 'categories',
        name: 'admin-categories',
        component: () => import('@/views/admin/CategoryView.vue')
      },
      {
        path: 'spus',
        name: 'admin-spus',
        component: () => import('@/views/admin/SpuView.vue')
      },
      {
        path: 'orders',
        name: 'admin-orders',
        component: () => import('@/views/admin/OrderView.vue')
      },
      {
        path: 'groupons',
        name: 'admin-groupons',
        component: () => import('@/views/admin/GrouponView.vue')
      },
      {
        path: 'coupons',
        name: 'admin-coupons',
        component: () => import('@/views/admin/CouponView.vue')
      },
      {
        path: 'seckills',
        name: 'admin-seckills',
        component: () => import('@/views/admin/SeckillView.vue')
      },
      {
        path: 'reviews',
        name: 'admin-reviews',
        component: () => import('@/views/admin/ReviewView.vue')
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    return savedPosition || { top: 0 }
  }
})

router.beforeEach((to) => {
  const userStore = useUserStore()

  if (to.meta.public) {
    return userStore.token ? homePath(userStore.userType) : true
  }

  if (!userStore.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  if (to.meta.roles && !to.meta.roles.includes(userStore.userType)) {
    return homePath(userStore.userType)
  }

  return true
})

export default router
