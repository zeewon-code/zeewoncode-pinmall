<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getCart,
  updateCartQuantity,
  selectCart,
  deleteCart,
  deleteSelectedCart
} from '@/api/cart'

const loading = ref(false)
const cart = ref(null)
const brokenImages = ref(new Set())
const router = useRouter()

const groups = computed(() => {
  const merged = new Map()
  for (const group of cart.value?.groups || []) {
    const key = group.merchantId ?? group.shopName ?? 'shop'
    if (!merged.has(key)) {
      merged.set(key, {
        merchantId: group.merchantId,
        shopName: group.shopName,
        items: []
      })
    }
    merged.get(key).items.push(...(group.items || []))
  }
  return [...merged.values()]
})

const allItems = computed(() => groups.value.flatMap((group) => group.items))

const selectedItems = computed(() => allItems.value.filter((item) => item.selected))

const selectedCount = computed(() =>
  selectedItems.value.reduce((sum, item) => sum + item.quantity, 0)
)

const totalQuantity = computed(() =>
  allItems.value.reduce((sum, item) => sum + item.quantity, 0)
)

const allSelected = computed(
  () => allItems.value.length > 0 && allItems.value.every((item) => item.selected)
)

const someSelected = computed(
  () => selectedItems.value.length > 0 && !allSelected.value
)

const totalAmount = computed(() =>
  selectedItems.value
    .reduce((sum, item) => sum + Number(item.price || 0) * item.quantity, 0)
    .toFixed(2)
)

function formatSpecs(specs) {
  if (!specs) return '默认规格'
  try {
    const parsed = JSON.parse(specs)
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      return Object.entries(parsed)
        .map(([key, value]) => `${key}: ${value}`)
        .join(' / ')
    }
  } catch (e) {
    // 非 JSON 时原样展示
  }
  return specs
}

function subtotal(item) {
  return (Number(item.price || 0) * item.quantity).toFixed(2)
}

function markBroken(id) {
  brokenImages.value.add(id)
}

async function fetchCart(showLoading = false) {
  if (showLoading) {
    loading.value = true
  }
  try {
    cart.value = await getCart()
  } catch (e) {
    cart.value = null
  } finally {
    if (showLoading) {
      loading.value = false
    }
  }
}

function groupAllSelected(group) {
  return group.items.length > 0 && group.items.every((item) => item.selected)
}

function groupIndeterminate(group) {
  const count = group.items.filter((item) => item.selected).length
  return count > 0 && count < group.items.length
}

function groupQuantity(group) {
  return group.items.reduce((sum, item) => sum + Number(item.quantity || 0), 0)
}

async function setSelection(ids, selected) {
  if (!ids.length) return
  allItems.value.forEach((item) => {
    if (ids.includes(item.id)) {
      item.selected = selected
    }
  })
  try {
    await selectCart({ ids, selected })
  } catch (e) {
    // 失败时以服务端数据为准
    await fetchCart()
  }
}

function toggleItem(item) {
  setSelection([item.id], !item.selected)
}

function toggleGroup(group) {
  setSelection(
    group.items.map((item) => item.id),
    !groupAllSelected(group)
  )
}

function toggleAll() {
  setSelection(
    allItems.value.map((item) => item.id),
    !allSelected.value
  )
}

async function handleQuantityChange(item, value) {
  const quantity = Number(value)
  if (!Number.isFinite(quantity) || quantity < 1) return
  const previous = item.quantity
  item.quantity = quantity
  try {
    await updateCartQuantity(item.id, { quantity })
  } catch (e) {
    item.quantity = previous
  }
}

async function handleRemove(item) {
  try {
    await ElMessageBox.confirm(`确定从购物车删除「${item.title}」吗？`, '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteCart(item.id)
    ElMessage.success('已删除')
    await fetchCart()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function handleRemoveSelected() {
  if (!selectedItems.value.length) {
    ElMessage.warning('请先勾选要删除的商品')
    return
  }
  try {
    await ElMessageBox.confirm('确定删除已勾选的商品吗？', '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteSelectedCart()
    ElMessage.success('已删除所选商品')
    await fetchCart()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

function handleCheckout() {
  if (!selectedItems.value.length) {
    ElMessage.warning('请先勾选要结算的商品')
    return
  }
  router.push('/checkout')
}

onMounted(() => fetchCart(true))
</script>

<template>
  <div class="cart-page">
    <header class="page-head">
      <h1>购物车</h1>
      <p class="page-subtitle">
        <span v-if="allItems.length">共 {{ totalQuantity }} 件商品</span>
        <span v-else>还没有添加商品</span>
      </p>
    </header>

    <router-link to="/products" class="continue-link">继续购物</router-link>

    <div v-if="loading" class="panel loading-panel">
      <div v-for="n in 3" :key="n" class="skeleton-row">
        <div class="sk sk-check" />
        <div class="sk sk-thumb" />
        <div class="skeleton-info">
          <div class="sk sk-line w60" />
          <div class="sk sk-line w30" />
        </div>
        <div class="sk sk-block" />
      </div>
    </div>

    <template v-else-if="allItems.length">
      <div class="panel cart-panel">
        <div class="cart-toolbar">
          <span class="toolbar-title">商品清单</span>
          <span class="toolbar-count">
            已选 {{ selectedItems.length }} 种 / {{ selectedCount }} 件
          </span>
        </div>

        <div
          v-for="group in groups"
          :key="group.merchantId ?? group.shopName"
          class="shop-group"
        >
          <div class="shop-head">
            <el-checkbox
              :model-value="groupAllSelected(group)"
              :indeterminate="groupIndeterminate(group)"
              @change="toggleGroup(group)"
            />
            <span class="shop-name">{{ group.shopName || '店铺' }}</span>
            <span class="shop-count">{{ groupQuantity(group) }} 件</span>
          </div>

          <div v-for="item in group.items" :key="item.id" class="cart-item">
            <el-checkbox
              class="item-check"
              :model-value="item.selected"
              @change="toggleItem(item)"
            />

            <router-link :to="`/spu/${item.spuId}`" class="item-thumb">
              <img
                v-if="item.image && !brokenImages.has(item.id)"
                :src="item.image"
                :alt="item.title"
                @error="markBroken(item.id)"
              />
              <span v-else class="thumb-empty">暂无图片</span>
            </router-link>

            <div class="item-info">
              <router-link :to="`/spu/${item.spuId}`" class="item-title">
                {{ item.title }}
              </router-link>
              <span class="item-specs">{{ formatSpecs(item.specs) }}</span>
              <span class="item-price"><i>¥</i>{{ item.price }}</span>
            </div>

            <div class="item-quantity">
              <el-input-number
                :model-value="item.quantity"
                :min="1"
                :max="99"
                size="small"
                @change="(value) => handleQuantityChange(item, value)"
              />
            </div>

            <div class="item-subtotal">
              <span class="subtotal-label">小计</span>
              <span class="subtotal-amount">¥{{ subtotal(item) }}</span>
            </div>

            <button type="button" class="item-remove" @click="handleRemove(item)">
              删除
            </button>
          </div>
        </div>
      </div>

      <div class="checkout-bar">
        <el-checkbox
          :model-value="allSelected"
          :indeterminate="someSelected"
          @change="toggleAll"
        >
          全选
        </el-checkbox>
        <button
          type="button"
          class="remove-selected"
          :disabled="!selectedItems.length"
          @click="handleRemoveSelected"
        >
          删除已选
        </button>

        <div class="checkout-right">
          <span class="selected-count">已选 {{ selectedCount }} 件</span>
          <span class="total-label">合计</span>
          <span class="total-amount"><i>¥</i>{{ totalAmount }}</span>
          <button type="button" class="checkout-btn" @click="handleCheckout">
            去结算
          </button>
        </div>
      </div>
    </template>

    <div v-else class="panel empty-panel">
      <el-empty description="购物车还是空的">
        <router-link to="/products">
          <el-button type="danger" round>去逛逛</el-button>
        </router-link>
      </el-empty>
    </div>
  </div>
</template>

<style scoped>
.cart-page {
  width: 100%;
}

.page-head h1 {
  margin: 0;
  font-size: 32px;
  line-height: 1.15;
  font-weight: 700;
  letter-spacing: -0.5px;
  color: var(--color-label);
}

.page-subtitle {
  margin: 6px 0 0;
  font-size: 15px;
  color: var(--color-label-secondary);
}

.continue-link {
  display: inline-flex;
  align-items: center;
  height: 36px;
  margin-top: var(--space-2);
  color: var(--color-brand);
  font-size: 15px;
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.cart-panel {
  margin-top: var(--space-4);
  overflow: hidden;
}

.cart-toolbar {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-separator);
}

.toolbar-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
}

.toolbar-count {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.shop-group + .shop-group {
  border-top: 8px solid var(--color-bg);
}

.shop-head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: 12px var(--space-5);
  background: #fafafc;
}

.shop-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
}

.shop-count {
  font-size: 12px;
  color: var(--color-label-secondary);
}

/* iOS 圆形勾选 */
.cart-page :deep(.el-checkbox__inner) {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  border-color: var(--color-label-tertiary);
}

.cart-page :deep(.el-checkbox__inner::after) {
  left: 6px;
  top: 3px;
}

.cart-page :deep(.el-checkbox__input.is-checked .el-checkbox__inner),
.cart-page :deep(.el-checkbox__input.is-indeterminate .el-checkbox__inner) {
  background-color: var(--color-brand);
  border-color: var(--color-brand);
}

.cart-item {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  padding: 18px var(--space-5);
  border-top: 1px solid var(--color-separator);
  transition: background-color var(--motion-fast) var(--ease-out);
}

.cart-item:hover {
  background: #fafafc;
}

.item-thumb {
  width: 88px;
  height: 88px;
  flex-shrink: 0;
  border-radius: 12px;
  overflow: hidden;
  background: var(--color-bg);
}

.item-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.thumb-empty {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--color-label-tertiary);
  font-size: 12px;
  background: #f7f7fa;
}

.item-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 7px;
}

.item-title {
  max-width: 100%;
  font-size: 14px;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-title:hover {
  color: var(--color-brand);
}

.item-specs {
  padding: 3px 9px;
  border-radius: 8px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 12px;
}

.item-price {
  color: var(--color-brand);
  font-size: 16px;
  font-weight: 600;
}

.item-price i {
  font-style: normal;
  font-size: 12px;
  margin-right: 1px;
}

.item-quantity {
  flex-shrink: 0;
}

.item-quantity :deep(.el-input__wrapper) {
  border-radius: 10px;
  background: var(--color-bg);
  box-shadow: none;
}

.item-subtotal {
  width: 96px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}

.subtotal-label {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.subtotal-amount {
  color: var(--color-brand);
  font-size: 16px;
  font-weight: 600;
}

.item-remove {
  flex-shrink: 0;
  padding: 4px 8px;
  border: none;
  background: none;
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: color var(--motion-fast) var(--ease-out);
}

.item-remove:hover {
  color: var(--color-brand);
}

.checkout-bar {
  position: sticky;
  bottom: 16px;
  z-index: 10;
  display: flex;
  align-items: center;
  gap: var(--space-4);
  margin-top: var(--space-4);
  padding: 14px var(--space-5);
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: saturate(180%) blur(20px);
  -webkit-backdrop-filter: saturate(180%) blur(20px);
  border-radius: var(--radius-card);
  box-shadow: 0 12px 30px rgba(0, 0, 0, 0.08);
}

.remove-selected {
  padding: 0;
  border: none;
  background: none;
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
}

.remove-selected:hover:not(:disabled) {
  color: var(--color-brand);
}

.remove-selected:disabled {
  color: var(--color-label-tertiary);
  cursor: not-allowed;
}

.checkout-right {
  margin-left: auto;
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.selected-count {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.total-label {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.total-amount {
  color: var(--color-brand);
  font-size: 26px;
  font-weight: 700;
  line-height: 1;
}

.total-amount i {
  font-style: normal;
  font-size: 14px;
  font-weight: 600;
  margin-right: 2px;
}

.checkout-btn {
  height: 44px;
  padding: 0 32px;
  margin-left: var(--space-2);
  border: none;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  color: #fff;
  font-family: inherit;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out);
}

.checkout-btn:hover {
  opacity: 0.9;
}

.empty-panel {
  margin-top: var(--space-4);
  padding: 48px 0;
}

/* 骨架屏 */
.loading-panel {
  margin-top: var(--space-4);
  padding: var(--space-5);
}

.skeleton-row {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  padding: var(--space-4) 0;
}

.skeleton-info {
  flex: 1;
}

.sk {
  background: #ececf1;
  border-radius: 8px;
  animation: pulse 1.4s ease-in-out infinite;
}

.sk-check {
  width: 20px;
  height: 20px;
  border-radius: 50%;
}

.sk-thumb {
  width: 88px;
  height: 88px;
  border-radius: 12px;
}

.sk-line {
  height: 12px;
  margin-bottom: 10px;
}

.sk-block {
  width: 96px;
  height: 36px;
  border-radius: 8px;
}

.w60 {
  width: 60%;
}

.w30 {
  width: 30%;
}


@media (max-width: 768px) {
  .page-head h1 {
    font-size: 28px;
  }

  .cart-toolbar,
  .shop-head,
  .cart-item {
    padding-left: var(--space-4);
    padding-right: var(--space-4);
  }

  .cart-item {
    flex-wrap: wrap;
    gap: var(--space-3);
  }

  .item-thumb {
    width: 72px;
    height: 72px;
  }

  .item-info {
    flex-basis: calc(100% - 120px);
  }

  .item-subtotal {
    width: auto;
    margin-left: auto;
  }

  .checkout-bar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    margin: 0;
    border-radius: 0;
    flex-wrap: nowrap;
    padding: 10px var(--space-4) calc(10px + env(safe-area-inset-bottom));
    border-top: 1px solid var(--color-separator);
    box-shadow: none;
  }

  .remove-selected {
    display: none;
  }

  .selected-count {
    display: none;
  }

  .checkout-btn {
    padding: 0 24px;
  }

  .cart-page {
    padding-bottom: 88px;
  }
}
</style>
