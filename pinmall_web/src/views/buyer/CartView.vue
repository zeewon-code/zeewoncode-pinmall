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
    <div class="page-head">
      <div class="head-left">
        <h1>购物车</h1>
        <span v-if="allItems.length" class="head-count">共 {{ totalQuantity }} 件商品</span>
      </div>
      <router-link to="/products" class="continue-link">继续购物 →</router-link>
    </div>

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
            <span class="shop-badge">店</span>
            <span class="shop-name">{{ group.shopName || '店铺' }}</span>
            <span class="shop-count">{{ group.items.length }} 件</span>
          </div>

          <div v-for="item in group.items" :key="item.id" class="cart-item">
            <el-checkbox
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

.page-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.head-left {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.page-head h1 {
  margin: 0;
  font-size: 22px;
  color: #222;
}

.head-count {
  font-size: 13px;
  color: #999;
}

.continue-link {
  font-size: 13px;
  color: #e02e24;
}

.continue-link:hover {
  text-decoration: underline;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.cart-panel {
  overflow: hidden;
}

.cart-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 15px 20px;
  border-bottom: 1px dashed #f0f0f0;
}

.toolbar-title {
  font-size: 15px;
  font-weight: 600;
  color: #222;
}

.toolbar-count {
  font-size: 12px;
  color: #a8abb2;
}

.shop-group + .shop-group {
  border-top: 8px solid #f7f8fa;
}

.shop-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 20px;
  background: #fffbfa;
}

.shop-badge {
  width: 20px;
  height: 20px;
  border-radius: 6px;
  background: #fff1f0;
  color: #e02e24;
  font-size: 11px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.shop-name {
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.shop-count {
  font-size: 12px;
  color: #a8abb2;
}

.cart-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 20px;
  border-top: 1px solid #f7f7f7;
  transition: background 0.2s;
}

.cart-item:hover {
  background: #fffcfb;
}

.item-thumb {
  width: 88px;
  height: 88px;
  flex-shrink: 0;
  border-radius: 10px;
  overflow: hidden;
  background: #f7f8fa;
  border: 1px solid #f2f2f2;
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
  color: #c0c4cc;
  font-size: 12px;
  background: linear-gradient(135deg, #fafbfc, #f2f3f5);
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
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-title:hover {
  color: #e02e24;
}

.item-specs {
  padding: 3px 9px;
  border-radius: 6px;
  background: #f7f8fa;
  color: #909399;
  font-size: 12px;
}

.item-price {
  color: #e02e24;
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
  color: #c0c4cc;
}

.subtotal-amount {
  color: #e02e24;
  font-size: 16px;
  font-weight: 600;
}

.item-remove {
  flex-shrink: 0;
  padding: 4px 8px;
  border: none;
  background: none;
  color: #a8abb2;
  font-size: 13px;
  cursor: pointer;
  transition: color 0.2s;
}

.item-remove:hover {
  color: #e02e24;
}

.checkout-bar {
  position: sticky;
  bottom: 16px;
  z-index: 10;
  display: flex;
  align-items: center;
  gap: 18px;
  margin-top: 16px;
  padding: 14px 20px;
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(10px);
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 12px 30px rgba(17, 24, 39, 0.1);
}

.remove-selected {
  border: none;
  background: none;
  padding: 0;
  font-size: 13px;
  color: #909399;
  cursor: pointer;
}

.remove-selected:hover:not(:disabled) {
  color: #e02e24;
}

.remove-selected:disabled {
  color: #d4d7de;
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
  color: #909399;
}

.total-label {
  font-size: 13px;
  color: #666;
}

.total-amount {
  color: #e02e24;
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
  padding: 0 36px;
  margin-left: 8px;
  border: none;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: 0 8px 18px rgba(224, 46, 36, 0.26);
  transition: transform 0.2s, box-shadow 0.2s;
}

.checkout-btn:hover {
  transform: translateY(-1px);
  box-shadow: 0 12px 24px rgba(224, 46, 36, 0.32);
}

.empty-panel {
  padding: 48px 0;
}

/* 骨架屏 */
.loading-panel {
  padding: 20px;
}

.skeleton-row {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px 0;
}

.skeleton-info {
  flex: 1;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-check {
  width: 18px;
  height: 18px;
  border-radius: 4px;
}

.sk-thumb {
  width: 88px;
  height: 88px;
  border-radius: 10px;
}

.sk-line {
  height: 12px;
  border-radius: 6px;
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

@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

@media (max-width: 768px) {
  .cart-item {
    flex-wrap: wrap;
    gap: 12px;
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
    flex-wrap: wrap;
    gap: 10px;
  }

  .checkout-right {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
