<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getSpuDetail } from '@/api/spu'
import { addCart } from '@/api/cart'
import { getAddresses } from '@/api/address'
import {
  initiateGroupon,
  joinGroupon,
  getSpuGroupons
} from '@/api/groupon'
import { getReviewList, getReviewStat } from '@/api/review'
import {
  addFavorite,
  removeFavorite,
  getFavoriteStatus
} from '@/api/favorite'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const adding = ref(false)
const detail = ref(null)
const selectedSkuId = ref(null)
const quantity = ref(1)
const activeImage = ref(0)
const brokenImages = ref(new Set())

const favorited = ref(false)
const favoriteLoading = ref(false)

async function loadFavoriteStatus(spuId) {
  favorited.value = false
  try {
    favorited.value = Boolean(await getFavoriteStatus(spuId))
  } catch (e) {
    favorited.value = false
  }
}

async function toggleFavorite() {
  if (favoriteLoading.value || !detail.value) return
  favoriteLoading.value = true
  try {
    if (favorited.value) {
      await removeFavorite(detail.value.id)
      favorited.value = false
      ElMessage.success('已取消收藏')
    } else {
      await addFavorite(detail.value.id)
      favorited.value = true
      ElMessage.success('已加入收藏')
    }
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    favoriteLoading.value = false
  }
}

const gallery = computed(() => {
  if (!detail.value) return []
  const images = [
    detail.value.mainImage,
    ...(detail.value.images || []),
    ...(detail.value.skus || []).map((sku) => sku.image)
  ].filter(Boolean)
  return [...new Set(images)]
})

const activeGroupons = computed(() =>
  (detail.value?.groupons || []).filter((g) => g.status === 1)
)

const selectedSku = computed(
  () => (detail.value?.skus || []).find((sku) => sku.id === selectedSkuId.value) || null
)

const grouponOfSelectedSku = computed(() => {
  if (!selectedSku.value) return null
  return activeGroupons.value.find((g) => g.skuId === selectedSku.value.id) || null
})

const priceRange = computed(() => {
  const prices = (detail.value?.skus || [])
    .filter((sku) => sku.status === 1)
    .map((sku) => Number(sku.price))
    .filter((n) => !Number.isNaN(n))
  if (!prices.length) return null
  const min = Math.min(...prices)
  const max = Math.max(...prices)
  return min === max ? min.toFixed(2) : `${min.toFixed(2)} ~ ${max.toFixed(2)}`
})

const displayPrice = computed(() => {
  if (selectedSku.value) return selectedSku.value.price
  return priceRange.value
})

const shippingText = computed(() => {
  if (!detail.value) return ''
  if (Number(detail.value.freeShipping ?? 1) === 1) return '包邮'
  return `运费 ¥${Number(detail.value.shippingFee || 0).toFixed(2)}`
})

const maxQuantity = computed(() => {
  if (selectedSku.value) return Math.max(1, selectedSku.value.stock ?? 1)
  return 99
})

const hasAvailableSku = computed(() =>
  (detail.value?.skus || []).some((sku) => sku.status === 1 && (sku.stock ?? 0) > 0)
)

const reviewStat = ref(null)
const reviews = ref([])
const reviewTotal = ref(0)
const reviewPage = ref(1)
const reviewSize = 5
const reviewRating = ref(null)
const reviewsLoading = ref(false)

const ratingOptions = computed(() => {
  const dist = reviewStat.value?.ratingDist || {}
  return [5, 4, 3, 2, 1].map((rating) => ({
    rating,
    count: Number(dist[String(rating)] || 0)
  }))
})

const avgRatingText = computed(() => {
  const avg = Number(reviewStat.value?.avgRating)
  return Number.isFinite(avg) && avg > 0 ? avg.toFixed(1) : '--'
})

const avgRatingStars = computed(() => {
  const avg = Number(reviewStat.value?.avgRating)
  return Number.isFinite(avg) ? Math.round(avg) : 0
})

const grouponRows = computed(() => {
  const skuMap = new Map((detail.value?.skus || []).map((sku) => [sku.id, sku]))
  return activeGroupons.value.map((g) => ({
    ...g,
    specs: formatSpecs(skuMap.get(g.skuId)?.specs)
  }))
})

// ===== 拼团交易 =====
const grouponDialogVisible = ref(false)
const grouponSubmitting = ref(false)
const grouponMode = ref('initiate')
const currentDefine = ref(null)
const currentInstance = ref(null)
const grouponQuantity = ref(1)
const grouponAddresses = ref([])
const grouponAddressId = ref(null)
const grouponLoadingAddress = ref(false)

const instanceDialogVisible = ref(false)
const instanceLoading = ref(false)
const instances = ref([])

const grouponAmount = computed(() => {
  const price = Number(currentDefine.value?.groupPrice || 0)
  return (price * Number(grouponQuantity.value || 1)).toFixed(2)
})

const selectedGrouponAddress = computed(
  () => grouponAddresses.value.find((item) => item.id === grouponAddressId.value) || null
)

async function loadGrouponAddresses() {
  if (grouponAddresses.value.length) return
  grouponLoadingAddress.value = true
  try {
    grouponAddresses.value = (await getAddresses()) || []
    const defaultAddress =
      grouponAddresses.value.find((addr) => addr.isDefault) || grouponAddresses.value[0] || null
    grouponAddressId.value = defaultAddress?.id ?? null
  } catch (e) {
    grouponAddresses.value = []
  } finally {
    grouponLoadingAddress.value = false
  }
}

function openInitiate(row) {
  grouponMode.value = 'initiate'
  currentDefine.value = row
  currentInstance.value = null
  grouponQuantity.value = 1
  grouponDialogVisible.value = true
  loadGrouponAddresses()
}

function openJoin(instance) {
  grouponMode.value = 'join'
  currentInstance.value = instance
  currentDefine.value = {
    id: instance.defineId,
    groupPrice: instance.groupPrice,
    targetCount: instance.targetCount
  }
  grouponQuantity.value = 1
  grouponDialogVisible.value = true
  loadGrouponAddresses()
}

async function openInstanceList(row) {
  instanceDialogVisible.value = true
  instanceLoading.value = true
  instances.value = []
  try {
    const data = await getSpuGroupons(route.params.id, { page: 1, size: 20 })
    const records = data?.records || []
    instances.value = records.filter(
      (item) => item.status === 0 && Number(item.currentCount) < Number(item.targetCount)
    )
  } catch (e) {
    instances.value = []
  } finally {
    instanceLoading.value = false
  }
}

async function submitGroupon() {
  if (!selectedGrouponAddress.value) {
    ElMessage.warning('请先选择收货地址')
    return
  }
  const qty = Number(grouponQuantity.value)
  if (!Number.isInteger(qty) || qty < 1) {
    ElMessage.warning('购买数量至少为 1')
    return
  }
  grouponSubmitting.value = true
  try {
    if (grouponMode.value === 'initiate') {
      await initiateGroupon({
        addressId: grouponAddressId.value,
        defineId: currentDefine.value.id,
        quantity: qty
      })
      ElMessage.success('开团成功，请在订单列表完成支付')
    } else {
      await joinGroupon(currentInstance.value.instanceId, {
        addressId: grouponAddressId.value,
        quantity: qty
      })
      ElMessage.success('参团成功，请在订单列表完成支付')
    }
    grouponDialogVisible.value = false
    instanceDialogVisible.value = false
    router.push({ path: '/orders', query: { status: 0 } })
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    grouponSubmitting.value = false
  }
}

function instanceRemain(instance) {
  return Math.max(0, Number(instance.targetCount) - Number(instance.currentCount))
}

/**
 * sku.specs 可能是 JSON 字符串（如 {"尺寸":"65寸"}），转成可读文本
 */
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

function markBroken(url) {
  brokenImages.value.add(url)
}

function isBroken(url) {
  return brokenImages.value.has(url)
}

function reviewImageList(review) {
  const raw = review?.images
  if (Array.isArray(raw)) return raw
  if (typeof raw === 'string' && raw.trim()) {
    try {
      const parsed = JSON.parse(raw)
      return Array.isArray(parsed) ? parsed : []
    } catch (e) {
      return []
    }
  }
  return []
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function syncMainImage(sku) {
  if (!sku?.image) return
  const index = gallery.value.indexOf(sku.image)
  if (index >= 0) activeImage.value = index
}

async function fetchReviewStat() {
  try {
    reviewStat.value = await getReviewStat(route.params.id)
  } catch (e) {
    reviewStat.value = null
  }
}

async function fetchReviews() {
  reviewsLoading.value = true
  try {
    const data = await getReviewList(route.params.id, {
      rating: reviewRating.value,
      page: reviewPage.value,
      size: reviewSize
    })
    reviews.value = data?.records || []
    reviewTotal.value = data?.total || 0
  } catch (e) {
    reviews.value = []
    reviewTotal.value = 0
  } finally {
    reviewsLoading.value = false
  }
}

function changeReviewRating(rating) {
  if (reviewRating.value === rating) return
  reviewRating.value = rating
  reviewPage.value = 1
  fetchReviews()
}

function handleReviewPageChange(page) {
  reviewPage.value = page
  fetchReviews()
}

async function fetchDetail() {
  loading.value = true
  detail.value = null
  selectedSkuId.value = null
  activeImage.value = 0
  brokenImages.value = new Set()
  reviewStat.value = null
  reviews.value = []
  reviewTotal.value = 0
  reviewPage.value = 1
  reviewRating.value = null
  favorited.value = false
  fetchReviewStat()
  fetchReviews()
  loadFavoriteStatus(route.params.id)
  try {
    const data = await getSpuDetail(route.params.id)
    detail.value = data
    const firstAvailable = (data?.skus || []).find(
      (sku) => sku.status === 1 && (sku.stock ?? 0) > 0
    )
    if (firstAvailable) {
      selectedSkuId.value = firstAvailable.id
      syncMainImage(firstAvailable)
    }
  } catch (e) {
    detail.value = null
  } finally {
    loading.value = false
  }
}

function selectSku(sku) {
  if (sku.status !== 1 || (sku.stock ?? 0) <= 0) return
  selectedSkuId.value = sku.id
  quantity.value = 1
  syncMainImage(sku)
}

async function handleAddCart() {
  if (!selectedSku.value) {
    ElMessage.warning('请先选择商品规格')
    return
  }
  const stock = selectedSku.value.stock ?? 0
  if (stock <= 0) {
    ElMessage.warning('该规格暂时缺货')
    return
  }
  if (quantity.value < 1 || quantity.value > stock) {
    ElMessage.warning(`购买数量需在 1 ~ ${stock} 之间`)
    return
  }
  adding.value = true
  try {
    await addCart({ skuId: selectedSku.value.id, quantity: quantity.value })
    ElMessage.success('已加入购物车')
  } catch (e) {
    // 错误提示已在请求拦截器中统一处理
  } finally {
    adding.value = false
  }
}

watch(maxQuantity, (max) => {
  if (quantity.value > max) {
    quantity.value = max
  }
})

watch(() => route.params.id, fetchDetail, { immediate: true })
</script>

<template>
  <div class="product-detail-page">
    <el-breadcrumb separator="/" class="breadcrumb">
      <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
      <el-breadcrumb-item :to="{ path: '/products' }">全部商品</el-breadcrumb-item>
      <el-breadcrumb-item>{{ detail?.title || '商品详情' }}</el-breadcrumb-item>
    </el-breadcrumb>

    <!-- 加载骨架 -->
    <div v-if="loading" class="panel main-panel">
      <div class="main">
        <div class="gallery">
          <div class="main-image sk-block" />
        </div>
        <div class="info">
          <div class="sk sk-line w80" />
          <div class="sk sk-line w50" />
          <div class="sk sk-price" />
          <div class="sk sk-line w40" />
          <div class="sk sk-line w70" />
          <div class="sk sk-button" />
        </div>
      </div>
    </div>

    <template v-else-if="detail">
      <div class="panel main-panel">
        <div class="main">
          <div class="gallery">
            <div class="main-image">
              <img
                v-if="gallery[activeImage] && !isBroken(gallery[activeImage])"
                :src="gallery[activeImage]"
                :alt="detail.title"
                @error="markBroken(gallery[activeImage])"
              />
              <div v-else class="image-empty">
                <span class="ph-icon" />
                <span>暂无图片</span>
              </div>
            </div>
            <div v-if="gallery.length > 1" class="thumbs">
              <button
                v-for="(img, index) in gallery"
                :key="img"
                type="button"
                class="thumb"
                :class="{ active: index === activeImage }"
                @click="activeImage = index"
              >
                <img v-if="!isBroken(img)" :src="img" alt="" @error="markBroken(img)" />
                <span v-else class="thumb-empty" />
              </button>
            </div>
          </div>

          <div class="info">
            <h1 class="title">{{ detail.title }}</h1>
            <p v-if="detail.subtitle" class="subtitle">{{ detail.subtitle }}</p>

            <div class="price-panel">
              <div class="price-main">
                <span class="price-label">到手价</span>
                <span v-if="displayPrice != null" class="price">
                  <i>¥</i>{{ displayPrice }}
                </span>
                <span v-else class="price-empty">暂无报价</span>
              </div>
              <div class="price-side">
                <span v-if="grouponOfSelectedSku" class="groupon-badge">
                  拼团价 ¥{{ grouponOfSelectedSku.groupPrice }}
                </span>
                <span v-if="selectedSku" class="selected-tip">
                  已选：{{ formatSpecs(selectedSku.specs) }}
                </span>
              </div>
            </div>

            <div class="meta-chips">
              <span class="meta-chip">已售 {{ detail.sales ?? 0 }}</span>
              <span class="meta-chip">店铺：{{ detail.shopName || '-' }}</span>
              <span v-if="shippingText" class="meta-chip">{{ shippingText }}</span>
            </div>

            <div class="sku-section">
              <div class="section-label">
                选择规格
                <span v-if="selectedSku" class="section-value">{{ formatSpecs(selectedSku.specs) }}</span>
              </div>
              <div class="sku-list">
                <button
                  v-for="sku in detail.skus || []"
                  :key="sku.id"
                  type="button"
                  class="sku-btn"
                  :class="{
                    active: sku.id === selectedSkuId,
                    disabled: sku.status !== 1 || (sku.stock ?? 0) <= 0
                  }"
                  @click="selectSku(sku)"
                >
                  <span class="sku-specs">{{ formatSpecs(sku.specs) }}</span>
                  <span class="sku-price">¥{{ sku.price }}</span>
                  <span class="sku-stock">
                    {{ sku.status !== 1 ? '已下架' : `库存 ${sku.stock ?? 0}` }}
                  </span>
                </button>
                <span v-if="!detail.skus || !detail.skus.length" class="muted">暂无规格</span>
              </div>
              <p v-if="!hasAvailableSku" class="stock-warning">该商品所有规格暂时缺货</p>
            </div>

            <div class="quantity-section">
              <div class="section-label">购买数量</div>
              <div class="quantity-row">
                <el-input-number
                  v-model="quantity"
                  :min="1"
                  :max="maxQuantity"
                  :disabled="!selectedSku"
                />
                <span v-if="selectedSku" class="stock-tip">
                  库存 {{ selectedSku.stock ?? 0 }} 件
                </span>
              </div>
            </div>

            <div class="actions">
              <button
                type="button"
                class="favorite-btn"
                :class="{ active: favorited }"
                :disabled="favoriteLoading"
                @click="toggleFavorite"
              >
                <span class="heart">{{ favorited ? '♥' : '♡' }}</span>
                {{ favorited ? '已收藏' : '收藏' }}
              </button>
              <button
                type="button"
                class="add-cart-btn"
                :disabled="!selectedSku || adding"
                @click="handleAddCart"
              >
                <svg
                  viewBox="0 0 24 24"
                  width="18"
                  height="18"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                >
                  <circle cx="9" cy="20" r="1.5" />
                  <circle cx="18" cy="20" r="1.5" />
                  <path d="M3 3h2l2.4 12.2a2 2 0 0 0 2 1.8h7.7a2 2 0 0 0 2-1.6L21 7H6" />
                </svg>
                {{ adding ? '加入中…' : '加入购物车' }}
              </button>
              <button type="button" class="cart-page-btn" @click="router.push('/cart')">
                查看购物车
              </button>
            </div>

            <ul class="services">
              <li><span class="dot" />正品保障</li>
              <li><span class="dot" />极速发货</li>
              <li><span class="dot" />七天无理由退货</li>
            </ul>
          </div>
        </div>
      </div>

      <div v-if="grouponRows.length" class="panel section-card">
        <div class="section-head">拼团活动</div>
        <div v-for="row in grouponRows" :key="row.id" class="groupon-row">
          <span class="groupon-tag">拼团</span>
          <span class="groupon-specs">规格：{{ row.specs }}</span>
          <span class="groupon-price">¥{{ row.groupPrice }}</span>
          <span class="groupon-desc">{{ row.targetCount }} 人成团</span>
          <span v-if="row.expireHours" class="groupon-desc">
            {{ row.expireHours }} 小时内成团
          </span>
          <span class="groupon-actions">
            <button type="button" class="groupon-join" @click="openInstanceList(row)">
              参与别人的团
            </button>
            <button type="button" class="groupon-start" @click="openInitiate(row)">
              立即开团
            </button>
          </span>
        </div>
      </div>

      <div class="panel section-card review-card">
        <div class="section-head">
          商品评价
          <span v-if="reviewStat?.total" class="section-count">共 {{ reviewStat.total }} 条</span>
        </div>

        <div class="review-summary">
          <div class="review-score">
            <span class="score-num">{{ avgRatingText }}</span>
            <div class="score-meta">
              <span class="stars">
                <span
                  v-for="n in 5"
                  :key="n"
                  class="star"
                  :class="{ active: n <= avgRatingStars }"
                >★</span>
              </span>
              <span class="score-label">综合评分</span>
            </div>
          </div>
          <div class="review-filters">
            <button
              type="button"
              class="review-filter"
              :class="{ active: reviewRating === null }"
              @click="changeReviewRating(null)"
            >
              全部
            </button>
            <button
              v-for="item in ratingOptions"
              :key="item.rating"
              type="button"
              class="review-filter"
              :class="{ active: reviewRating === item.rating }"
              :disabled="item.count === 0 && reviewRating !== item.rating"
              @click="changeReviewRating(item.rating)"
            >
              {{ item.rating }} 星<em>{{ item.count }}</em>
            </button>
          </div>
        </div>

        <div v-loading="reviewsLoading" class="review-list">
          <template v-if="reviews.length">
            <div v-for="review in reviews" :key="review.id" class="review-item">
              <div class="review-head">
                <img
                  v-if="review.avatar && !isBroken(review.avatar)"
                  class="review-avatar"
                  :src="review.avatar"
                  alt=""
                  @error="markBroken(review.avatar)"
                />
                <span v-else class="review-avatar avatar-fallback">
                  {{ (review.nickname || '匿').slice(0, 1) }}
                </span>
                <span class="review-name">{{ review.nickname || '匿名用户' }}</span>
                <span class="stars">
                  <span
                    v-for="n in 5"
                    :key="n"
                    class="star"
                    :class="{ active: n <= review.rating }"
                  >★</span>
                </span>
                <span class="review-date">{{ formatDate(review.createdAt) }}</span>
              </div>
              <p class="review-content">{{ review.content || '该用户没有填写评价内容' }}</p>
              <div v-if="reviewImageList(review).length" class="review-images">
                <div
                  v-for="img in reviewImageList(review).slice(0, 4)"
                  :key="img"
                  class="review-image"
                >
                  <img v-if="!isBroken(img)" :src="img" alt="" @error="markBroken(img)" />
                  <span v-else class="review-image-empty" />
                </div>
                <span v-if="reviewImageList(review).length > 4" class="review-more">
                  +{{ reviewImageList(review).length - 4 }}
                </span>
              </div>
            </div>
          </template>
          <el-empty
            v-else-if="!reviewsLoading"
            description="暂无评价，购买后可发表评价"
            :image-size="60"
          />
        </div>

        <div v-if="reviewTotal > reviewSize" class="review-pager">
          <el-pagination
            size="small"
            background
            layout="prev, pager, next"
            :total="reviewTotal"
            :page-size="reviewSize"
            :current-page="reviewPage"
            @current-change="handleReviewPageChange"
          />
        </div>
      </div>

      <div class="panel section-card">
        <div class="section-head">商品详情</div>
        <div v-if="detail.details" class="details-text">{{ detail.details }}</div>
        <el-empty v-else description="暂无详情" :image-size="80" />
      </div>
    </template>

    <div v-else class="panel empty-panel">
      <el-empty description="商品不存在或已下架" />
    </div>

    <el-dialog
      v-model="instanceDialogVisible"
      title="可参与的拼团"
      width="520px"
      append-to-body
    >
      <div v-loading="instanceLoading" class="instance-dialog">
        <div v-for="instance in instances" :key="instance.instanceId" class="instance-row">
          <div class="instance-main">
            <div class="instance-top">
              <span class="instance-leader">{{ instance.leaderNickname || '团长' }}</span>
              <span class="instance-tag">还差 {{ instanceRemain(instance) }} 人</span>
            </div>
            <span class="instance-meta">
              {{ instance.currentCount }} / {{ instance.targetCount }} 人 · 到期
              {{ formatDate(instance.expireAt) }}
            </span>
          </div>
          <button type="button" class="instance-join" @click="openJoin(instance)">
            ¥{{ instance.groupPrice }} 参团
          </button>
        </div>
        <div v-if="!instanceLoading && !instances.length" class="instance-empty">
          暂无正在进行的拼团，你可以直接开团
        </div>
      </div>
    </el-dialog>

    <el-dialog
      v-model="grouponDialogVisible"
      :title="grouponMode === 'initiate' ? '发起拼团' : '参与拼团'"
      width="480px"
      append-to-body
    >
      <div class="groupon-dialog">
        <div class="dialog-summary">
          <span class="dialog-label">拼团价</span>
          <span class="dialog-price">¥{{ currentDefine?.groupPrice }}</span>
          <span class="dialog-desc">{{ currentDefine?.targetCount }} 人成团</span>
        </div>

        <div class="dialog-row">
          <span class="dialog-label">收货地址</span>
          <el-select
            v-model="grouponAddressId"
            :loading="grouponLoadingAddress"
            placeholder="请选择收货地址"
            style="width: 100%"
          >
            <el-option
              v-for="addr in grouponAddresses"
              :key="addr.id"
              :label="`${addr.receiverName} ${addr.receiverPhone} ${addr.province}${addr.city}${addr.district}${addr.detail}`"
              :value="addr.id"
            />
          </el-select>
          <router-link v-if="!grouponAddresses.length" to="/addresses" class="dialog-link">
            去添加收货地址 →
          </router-link>
        </div>

        <div class="dialog-row">
          <span class="dialog-label">购买数量</span>
          <el-input-number v-model="grouponQuantity" :min="1" :max="99" />
        </div>

        <div class="dialog-total">
          应付金额 <span>¥{{ grouponAmount }}</span>
        </div>
      </div>
      <template #footer>
        <el-button @click="grouponDialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="grouponSubmitting" @click="submitGroupon">
          {{ grouponMode === 'initiate' ? '确认开团' : '确认参团' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.product-detail-page {
  width: 100%;
}

.breadcrumb {
  margin-bottom: 16px;
  font-size: 13px;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.main-panel {
  padding: 28px;
  margin-bottom: 16px;
}

.main {
  display: flex;
  gap: 36px;
}

/* 图集 */
.gallery {
  width: 420px;
  flex-shrink: 0;
}

.main-image {
  width: 420px;
  height: 420px;
  border-radius: 12px;
  overflow: hidden;
  background: #f7f8fa;
  border: 1px solid #f2f2f2;
}

.main-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.35s;
}

.main-image:hover img {
  transform: scale(1.06);
}

.image-empty {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: #c0c4cc;
  font-size: 13px;
  background: linear-gradient(135deg, #fafbfc, #f2f3f5);
}

.ph-icon {
  width: 44px;
  height: 36px;
  border: 2px solid #d9dde3;
  border-radius: 8px;
  position: relative;
}

.ph-icon::before {
  content: '';
  position: absolute;
  left: 6px;
  bottom: 5px;
  width: 13px;
  height: 13px;
  background: #d9dde3;
  clip-path: polygon(50% 0, 100% 100%, 0 100%);
}

.ph-icon::after {
  content: '';
  position: absolute;
  right: 6px;
  top: 6px;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #d9dde3;
}

.thumbs {
  margin-top: 12px;
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.thumb {
  width: 64px;
  height: 64px;
  padding: 0;
  border: 2px solid transparent;
  border-radius: 10px;
  overflow: hidden;
  cursor: pointer;
  background: #f7f8fa;
  transition: border-color 0.2s;
}

.thumb:hover {
  border-color: #ffb3ab;
}

.thumb.active {
  border-color: #e02e24;
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.thumb-empty {
  display: block;
  width: 100%;
  height: 100%;
  background: linear-gradient(135deg, #fafbfc, #f2f3f5);
}

/* 右侧信息 */
.info {
  flex: 1;
  min-width: 0;
}

.title {
  margin: 0;
  font-size: 24px;
  line-height: 32px;
  color: #222;
}

.subtitle {
  margin: 10px 0 0;
  color: #909399;
  font-size: 14px;
}

.price-panel {
  margin-top: 18px;
  padding: 16px 20px;
  border-radius: 12px;
  background: linear-gradient(120deg, #fff6f4, #ffece8);
  border: 1px solid #ffe0da;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.price-main {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.price-label {
  font-size: 13px;
  color: #a06a63;
}

.price {
  color: #e02e24;
  font-size: 34px;
  font-weight: 700;
  line-height: 1;
}

.price i {
  font-style: normal;
  font-size: 18px;
  font-weight: 600;
  margin-right: 2px;
}

.price-empty {
  color: #a06a63;
  font-size: 18px;
}

.price-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

.groupon-badge {
  padding: 4px 10px;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  box-shadow: 0 4px 10px rgba(224, 46, 36, 0.25);
}

.selected-tip {
  font-size: 12px;
  color: #a06a63;
  max-width: 260px;
  text-align: right;
}

.meta-chips {
  margin-top: 16px;
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.meta-chip {
  padding: 5px 12px;
  border-radius: 999px;
  background: #f7f8fa;
  color: #777;
  font-size: 12px;
}

.sku-section,
.quantity-section {
  margin-top: 22px;
}

.section-label {
  display: flex;
  align-items: baseline;
  gap: 10px;
  font-size: 14px;
  color: #333;
  font-weight: 600;
  margin-bottom: 12px;
}

.section-value {
  font-size: 12px;
  font-weight: 400;
  color: #e02e24;
}

.sku-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.sku-btn {
  position: relative;
  min-width: 128px;
  padding: 11px 16px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  border: 1px solid #e8e8e8;
  border-radius: 10px;
  background: #fafafa;
  cursor: pointer;
  transition: all 0.2s;
}

.sku-btn:hover {
  border-color: #ff9d90;
  background: #fff8f7;
}

.sku-btn.active {
  border-color: #e02e24;
  background: #fff5f3;
  box-shadow: 0 4px 12px rgba(224, 46, 36, 0.12);
}

.sku-btn.active::after {
  content: '✓';
  position: absolute;
  top: 0;
  right: 0;
  width: 18px;
  height: 18px;
  border-radius: 0 9px 0 9px;
  background: #e02e24;
  color: #fff;
  font-size: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.sku-btn.disabled {
  color: #c0c4cc;
  background: #f5f7fa;
  border-color: #eee;
  cursor: not-allowed;
  opacity: 0.7;
}

.sku-specs {
  font-size: 14px;
  color: #333;
}

.sku-btn.disabled .sku-specs {
  color: #c0c4cc;
}

.sku-price {
  color: #e02e24;
  font-size: 13px;
  font-weight: 600;
}

.sku-btn.disabled .sku-price {
  color: #c0c4cc;
}

.sku-stock {
  font-size: 12px;
  color: #a8abb2;
}

.quantity-row {
  display: flex;
  align-items: center;
  gap: 14px;
}

.stock-tip {
  color: #a8abb2;
  font-size: 13px;
}

.actions {
  margin-top: 26px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.cart-page-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 48px;
  padding: 0 28px;
  border: 1px solid #ffd0c9;
  border-radius: 999px;
  background: #fff7f5;
  color: #e02e24;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s;
}

.cart-page-btn:hover {
  background: #fff1f0;
  border-color: #e02e24;
}

.favorite-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 48px;
  padding: 0 22px;
  border-radius: 999px;
  border: 1px solid #ffd0c9;
  background: #fff;
  color: #e02e24;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s;
}

.favorite-btn:hover {
  background: #fff5f3;
}

.favorite-btn.active {
  background: #fff1f0;
  border-color: #e02e24;
  font-weight: 600;
}

.favorite-btn .heart {
  font-size: 18px;
  line-height: 1;
}

.add-cart-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-width: 220px;
  height: 48px;
  padding: 0 32px;
  border: none;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: 0 10px 22px rgba(224, 46, 36, 0.28);
  transition: transform 0.2s, box-shadow 0.2s, opacity 0.2s;
}

.add-cart-btn:hover:not(:disabled) {
  transform: translateY(-2px);
  box-shadow: 0 14px 28px rgba(224, 46, 36, 0.34);
}

.add-cart-btn:disabled {
  background: #f0b8b3;
  box-shadow: none;
  cursor: not-allowed;
}

.services {
  margin: 24px 0 0;
  padding: 14px 18px;
  list-style: none;
  display: flex;
  gap: 28px;
  flex-wrap: wrap;
  background: #fafbfc;
  border-radius: 10px;
  color: #888;
  font-size: 13px;
}

.services li {
  display: flex;
  align-items: center;
  gap: 6px;
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #35b26b;
}

/* 底部卡片 */
.section-card {
  padding: 22px 24px;
  margin-bottom: 16px;
}

.section-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  font-size: 16px;
  font-weight: 600;
  color: #222;
}

.section-head::before {
  content: '';
  width: 4px;
  height: 16px;
  border-radius: 2px;
  background: linear-gradient(180deg, #ff6a3d, #e02e24);
}

.groupon-row {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  padding: 12px 16px;
  margin-bottom: 10px;
  border-radius: 10px;
  background: #fff8f7;
  border: 1px solid #ffe6e1;
  font-size: 14px;
  color: #666;
}

.groupon-row:last-child {
  margin-bottom: 0;
}

.groupon-tag {
  padding: 2px 9px;
  border-radius: 6px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
}

.groupon-price {
  color: #e02e24;
  font-size: 17px;
  font-weight: 700;
}

.groupon-desc {
  color: #999;
  font-size: 13px;
}

.groupon-actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.groupon-join,
.groupon-start {
  height: 30px;
  padding: 0 16px;
  border-radius: 999px;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.groupon-join {
  border: 1px solid #ffd0c9;
  background: #fff;
  color: #e02e24;
}

.groupon-join:hover {
  background: #fff1f0;
}

.groupon-start {
  border: none;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-weight: 500;
  box-shadow: 0 4px 12px rgba(224, 46, 36, 0.24);
}

.groupon-start:hover {
  transform: translateY(-1px);
}

/* 拼团弹窗 */
.instance-dialog {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 80px;
}

.instance-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 12px 14px;
  border-radius: 10px;
  border: 1px solid #f2f2f2;
  background: #fcfcfd;
}

.instance-main {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.instance-top {
  display: flex;
  align-items: center;
  gap: 10px;
}

.instance-leader {
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.instance-tag {
  padding: 1px 8px;
  border-radius: 999px;
  background: #fff1f0;
  color: #e02e24;
  font-size: 11px;
}

.instance-meta {
  font-size: 12px;
  color: #a8abb2;
}

.instance-join {
  flex-shrink: 0;
  height: 30px;
  padding: 0 16px;
  border: none;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
}

.instance-empty {
  padding: 20px 0;
  text-align: center;
  font-size: 13px;
  color: #a8abb2;
}

.groupon-dialog {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.dialog-summary {
  display: flex;
  align-items: baseline;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #fff7f5;
}

.dialog-price {
  font-size: 20px;
  font-weight: 700;
  color: #e02e24;
}

.dialog-desc {
  font-size: 12px;
  color: #909399;
}

.dialog-row {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.dialog-label {
  font-size: 13px;
  color: #666;
}

.dialog-link {
  font-size: 12px;
  color: #e02e24;
}

.dialog-total {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding-top: 12px;
  border-top: 1px dashed #f0f0f0;
  font-size: 13px;
  color: #666;
}

.dialog-total span {
  font-size: 22px;
  font-weight: 700;
  color: #e02e24;
}

/* 库存提示 */
.stock-warning {
  margin: 12px 0 0;
  font-size: 13px;
  color: #e6a23c;
}

.section-count {
  font-size: 12px;
  font-weight: 400;
  color: #a8abb2;
}

/* 商品评价 */
.review-summary {
  display: flex;
  align-items: center;
  gap: 32px;
  padding: 16px 20px;
  margin-bottom: 8px;
  border-radius: 12px;
  background: linear-gradient(120deg, #fff9f4, #fff4f1);
  border: 1px solid #ffefe8;
}

.review-score {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

.score-num {
  font-size: 36px;
  font-weight: 700;
  color: #e02e24;
  line-height: 1;
}

.score-meta {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.stars {
  display: inline-flex;
  gap: 1px;
  line-height: 1;
}

.star {
  font-size: 14px;
  color: #e4e7ed;
}

.star.active {
  color: #ff8f1f;
}

.score-label {
  font-size: 12px;
  color: #a8abb2;
}

.review-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.review-filter {
  padding: 6px 12px;
  border: 1px solid #ffe0d8;
  border-radius: 999px;
  background: #fff;
  color: #666;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
}

.review-filter em {
  margin-left: 3px;
  font-style: normal;
  color: #a8abb2;
}

.review-filter:hover:not(:disabled) {
  border-color: #e02e24;
  color: #e02e24;
}

.review-filter.active {
  border-color: #e02e24;
  background: #fff1f0;
  color: #e02e24;
  font-weight: 600;
}

.review-filter.active em {
  color: #e02e24;
}

.review-filter:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.review-list {
  min-height: 80px;
  margin-top: 6px;
}

.review-item {
  padding: 16px 4px;
  border-bottom: 1px dashed #f0f0f0;
}

.review-item:last-child {
  border-bottom: none;
}

.review-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.review-avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  object-fit: cover;
  flex-shrink: 0;
  background: #f5f7fa;
}

.avatar-fallback {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #ffb199, #e02e24);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
}

.review-name {
  font-size: 13px;
  font-weight: 500;
  color: #333;
}

.review-date {
  margin-left: auto;
  font-size: 12px;
  color: #c0c4cc;
}

.review-content {
  margin: 10px 0 0 40px;
  font-size: 14px;
  line-height: 1.7;
  color: #555;
  word-break: break-word;
}

.review-images {
  display: flex;
  gap: 8px;
  margin: 10px 0 0 40px;
  flex-wrap: wrap;
}

.review-image {
  width: 68px;
  height: 68px;
  border-radius: 8px;
  overflow: hidden;
  background: #f5f7fa;
  border: 1px solid #f2f2f2;
}

.review-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.review-image-empty {
  display: block;
  width: 100%;
  height: 100%;
  background: linear-gradient(135deg, #fafbfc, #f2f3f5);
}

.review-more {
  align-self: flex-end;
  font-size: 12px;
  color: #a8abb2;
}

.review-pager {
  margin-top: 12px;
  display: flex;
  justify-content: flex-end;
}

.details-text {
  white-space: pre-wrap;
  word-break: break-word;
  color: #606266;
  font-size: 14px;
  line-height: 1.9;
}

.empty-panel {
  padding: 40px 0;
}

.muted {
  color: #909399;
}

/* 骨架屏 */
.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-block {
  border-radius: 12px;
}

.sk-line {
  height: 14px;
  border-radius: 7px;
  margin-bottom: 16px;
}

.sk-price {
  height: 78px;
  border-radius: 12px;
  margin: 24px 0;
}

.sk-button {
  width: 220px;
  height: 48px;
  border-radius: 999px;
  margin-top: 26px;
}

.w80 {
  width: 80%;
}

.w70 {
  width: 70%;
}

.w50 {
  width: 50%;
}

.w40 {
  width: 40%;
}

@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

@media (max-width: 900px) {
  .main {
    flex-direction: column;
  }

  .gallery {
    width: 100%;
    max-width: 420px;
    margin: 0 auto;
  }

  .main-image {
    width: 100%;
    height: auto;
    aspect-ratio: 1 / 1;
  }

  .price-panel {
    flex-direction: column;
    align-items: flex-start;
  }

  .price-side {
    align-items: flex-start;
  }

  .review-summary {
    flex-direction: column;
    align-items: flex-start;
    gap: 12px;
  }

  .review-content,
  .review-images {
    margin-left: 0;
  }
}
</style>
