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
    <router-link to="/products" class="back-link">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="m15 6-6 6 6 6" />
      </svg>
      全部商品
    </router-link>

    <!-- 加载骨架 -->
    <div v-if="loading" class="panel skeleton-panel">
      <div class="skeleton-grid">
        <div class="sk sk-image" />
        <div class="skeleton-info">
          <div class="sk sk-line w80" />
          <div class="sk sk-line w50" />
          <div class="sk sk-price" />
          <div class="sk sk-line w70" />
          <div class="sk sk-button" />
        </div>
      </div>
    </div>

    <template v-else-if="detail">
      <section class="panel product-panel">
        <div class="product-main">
          <div class="gallery">
            <div class="main-image">
              <img
                v-if="gallery[activeImage] && !isBroken(gallery[activeImage])"
                :src="gallery[activeImage]"
                :alt="detail.title"
                @error="markBroken(gallery[activeImage])"
              />
              <div v-else class="image-empty">暂无图片</div>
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
              <span class="price-label">到手价</span>
              <span v-if="displayPrice != null" class="price">
                <i>¥</i>{{ displayPrice }}
              </span>
              <span v-else class="price-empty">暂无报价</span>
              <span v-if="grouponOfSelectedSku" class="groupon-badge">
                拼团价 ¥{{ grouponOfSelectedSku.groupPrice }}
              </span>
            </div>

            <div class="meta-chips">
              <span class="meta-chip">已售 {{ detail.sales ?? 0 }}</span>
              <router-link
                v-if="detail.merchantId"
                class="meta-chip shop-link"
                :to="`/shops/${detail.merchantId}`"
              >
                {{ detail.shopName || '店铺' }}
                <span class="shop-arrow">›</span>
              </router-link>
              <span v-else class="meta-chip">{{ detail.shopName || '-' }}</span>
              <span v-if="shippingText" class="meta-chip">{{ shippingText }}</span>
            </div>

            <div class="sku-section">
              <div class="section-label">
                选择规格
                <span v-if="selectedSku" class="section-value">
                  {{ formatSpecs(selectedSku.specs) }}
                </span>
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
                :aria-label="favorited ? '取消收藏' : '收藏'"
                @click="toggleFavorite"
              >
                <svg class="heart" viewBox="0 0 24 24" aria-hidden="true">
                  <path d="M12 20s-7-4.35-7-9a4 4 0 0 1 7-2.65A4 4 0 0 1 19 11c0 4.65-7 9-7 9Z" />
                </svg>
                <span class="favorite-text">{{ favorited ? '已收藏' : '收藏' }}</span>
              </button>
              <button
                type="button"
                class="add-cart-btn"
                :disabled="!selectedSku || adding"
                @click="handleAddCart"
              >
                {{ adding ? '加入中…' : '加入购物车' }}
              </button>
              <button type="button" class="cart-page-btn" @click="router.push('/cart')">
                查看购物车
              </button>
            </div>

            <ul class="services">
              <li>
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
                正品保障
              </li>
              <li>
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
                极速发货
              </li>
              <li>
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
                七天无理由退货
              </li>
            </ul>
          </div>
        </div>
      </section>

      <section v-if="grouponRows.length" class="panel section-card">
        <div class="section-head">拼团活动</div>
        <div v-for="row in grouponRows" :key="row.id" class="groupon-row">
          <span class="groupon-tag">拼团</span>
          <span class="groupon-specs">{{ row.specs }}</span>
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
      </section>

      <section class="panel section-card">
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
      </section>

      <section class="panel section-card">
        <div class="section-head">商品详情</div>
        <div v-if="detail.details" class="details-text">{{ detail.details }}</div>
        <el-empty v-else description="暂无详情" :image-size="80" />
      </section>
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

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 36px;
  margin-bottom: var(--space-3);
  color: var(--color-brand);
  font-size: 15px;
}

.back-link svg {
  width: 20px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.product-panel {
  padding: var(--space-5);
}

.product-main {
  display: flex;
  gap: var(--space-6);
  align-items: flex-start;
}

.gallery {
  width: 44%;
  flex-shrink: 0;
}

.main-image {
  aspect-ratio: 1 / 1;
  border-radius: var(--radius-card);
  overflow: hidden;
  background: var(--color-bg);
  display: flex;
  align-items: center;
  justify-content: center;
}

.main-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.image-empty {
  color: var(--color-label-tertiary);
  font-size: 13px;
}

.thumbs {
  display: flex;
  gap: var(--space-2);
  margin-top: var(--space-3);
  overflow-x: auto;
  scrollbar-width: none;
}

.thumbs::-webkit-scrollbar {
  display: none;
}

.thumb {
  width: 64px;
  height: 64px;
  flex-shrink: 0;
  padding: 0;
  border: 2px solid transparent;
  border-radius: 12px;
  overflow: hidden;
  background: var(--color-bg);
  cursor: pointer;
  transition: border-color var(--motion-fast) var(--ease-out);
}

.thumb.active {
  border-color: var(--color-brand);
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
  background: #ececf1;
}

.info {
  flex: 1;
  min-width: 0;
}

.title {
  margin: 0;
  font-size: 24px;
  line-height: 1.3;
  font-weight: 700;
  letter-spacing: -0.3px;
  color: var(--color-label);
}

.subtitle {
  margin: var(--space-2) 0 0;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.price-panel {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: var(--space-4);
  padding: 14px var(--space-4);
  border-radius: var(--radius-card);
  background: var(--color-bg);
}

.price-label {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.price {
  font-size: 30px;
  font-weight: 700;
  letter-spacing: -0.5px;
  color: var(--color-brand);
}

.price i {
  font-style: normal;
  font-size: 16px;
  margin-right: 2px;
}

.price-empty {
  font-size: 16px;
  color: var(--color-label-secondary);
}

.groupon-badge {
  margin-left: auto;
  padding: 4px 10px;
  border-radius: 8px;
  background: rgba(255, 149, 0, 0.16);
  color: #c86a00;
  font-size: 13px;
  font-weight: 600;
}

.meta-chips {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin-top: var(--space-3);
}

.meta-chip {
  padding: 4px 10px;
  border-radius: 8px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 12px;
}

.shop-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  color: var(--color-brand);
  text-decoration: none;
  transition: background-color var(--motion-fast) var(--ease-out);
}

.shop-link:hover {
  background: var(--color-brand-tint);
}

.shop-arrow {
  font-size: 14px;
  line-height: 1;
}

.sku-section,
.quantity-section {
  margin-top: var(--space-5);
}

.section-label {
  display: flex;
  align-items: baseline;
  gap: var(--space-2);
  margin-bottom: 10px;
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
}

.section-value {
  font-size: 13px;
  font-weight: 400;
  color: var(--color-label-secondary);
}

.sku-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.sku-btn {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 10px 14px;
  border: 1.5px solid transparent;
  border-radius: 12px;
  background: var(--color-bg);
  color: var(--color-label);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.sku-btn:hover {
  background: #e9e9ee;
}

.sku-btn.active {
  border-color: var(--color-brand);
  background: var(--color-brand-tint);
}

.sku-btn.disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.sku-specs {
  font-size: 14px;
  font-weight: 600;
}

.sku-price {
  font-size: 13px;
  color: var(--color-brand);
}

.sku-stock {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.muted {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.stock-warning {
  margin: 10px 0 0;
  font-size: 13px;
  color: var(--color-brand);
}

.quantity-row {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}

.quantity-row :deep(.el-input-number) {
  width: 140px;
}

.quantity-row :deep(.el-input__wrapper) {
  border-radius: 10px;
  background: var(--color-bg);
  box-shadow: none;
}

.stock-tip {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: var(--space-5);
}

.favorite-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 44px;
  padding: 0 var(--space-4);
  border: none;
  border-radius: 12px;
  background: var(--color-bg);
  color: var(--color-label);
  font-family: inherit;
  font-size: 15px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out);
}

.favorite-btn.active {
  color: var(--color-brand);
  background: var(--color-brand-tint);
}

.heart {
  width: 18px;
  height: 18px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linejoin: round;
}

.favorite-btn.active .heart {
  fill: currentColor;
}

.add-cart-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 1;
  min-width: 180px;
  height: 44px;
  border: none;
  border-radius: 12px;
  background: var(--color-brand);
  color: #fff;
  font-family: inherit;
  font-size: 16px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out);
}

.add-cart-btn:hover {
  opacity: 0.9;
}

.add-cart-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.cart-page-btn {
  height: 44px;
  padding: 0 18px;
  border: none;
  border-radius: 12px;
  background: var(--color-bg);
  color: var(--color-label);
  font-family: inherit;
  font-size: 15px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out);
}

.cart-page-btn:hover {
  background: #e9e9ee;
}

.services {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-4);
  margin: var(--space-5) 0 0;
  padding: 0;
  list-style: none;
}

.services li {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.services svg {
  width: 16px;
  height: 16px;
  color: #34c759;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.4;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.section-card {
  margin-top: var(--space-4);
  padding: var(--space-5);
}

.section-head {
  display: flex;
  align-items: baseline;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
  font-size: 18px;
  font-weight: 700;
  letter-spacing: -0.2px;
  color: var(--color-label);
}

.section-count {
  font-size: 13px;
  font-weight: 400;
  color: var(--color-label-secondary);
}

.groupon-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  padding: 14px 0;
  border-top: 1px solid var(--color-separator);
}

.groupon-row:first-of-type {
  padding-top: 0;
  border-top: none;
}

.groupon-tag {
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--color-brand-tint);
  color: var(--color-brand);
  font-size: 12px;
  font-weight: 600;
}

.groupon-specs {
  font-size: 14px;
  color: var(--color-label);
}

.groupon-price {
  font-size: 18px;
  font-weight: 700;
  color: var(--color-brand);
}

.groupon-desc {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.groupon-actions {
  display: flex;
  gap: var(--space-2);
  margin-left: auto;
}

.groupon-join,
.groupon-start {
  height: 34px;
  padding: 0 14px;
  border: none;
  border-radius: 10px;
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
}

.groupon-join {
  background: var(--color-bg);
  color: var(--color-label);
}

.groupon-start {
  background: var(--color-brand);
  color: #fff;
  font-weight: 600;
}

.review-summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-5);
  padding: var(--space-4);
  border-radius: var(--radius-card);
  background: var(--color-bg);
}

.review-score {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}

.score-num {
  font-size: 34px;
  font-weight: 700;
  letter-spacing: -1px;
  color: var(--color-label);
}

.score-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.stars {
  display: inline-flex;
  gap: 2px;
}

.star {
  font-size: 13px;
  color: #d1d1d6;
}

.star.active {
  color: #ff9500;
}

.score-label {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.review-filters {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.review-filter {
  height: 32px;
  padding: 0 12px;
  border: none;
  border-radius: 8px;
  background: var(--color-surface);
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out);
}

.review-filter.active {
  background: var(--color-brand);
  color: #fff;
  font-weight: 600;
}

.review-filter:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.review-filter em {
  margin-left: 4px;
  font-style: normal;
  opacity: 0.8;
}

.review-list {
  min-height: 80px;
  margin-top: var(--space-2);
}

.review-item {
  padding: var(--space-4) 0;
  border-bottom: 1px solid var(--color-separator);
}

.review-item:last-child {
  border-bottom: none;
}

.review-head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.review-avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  object-fit: cover;
}

.avatar-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 13px;
}

.review-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
}

.review-date {
  margin-left: auto;
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.review-content {
  margin: 10px 0 0;
  font-size: 14px;
  line-height: 1.6;
  color: var(--color-label);
  white-space: pre-wrap;
}

.review-images {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin-top: 10px;
}

.review-image {
  width: 72px;
  height: 72px;
  border-radius: 10px;
  overflow: hidden;
  background: var(--color-bg);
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
  background: #ececf1;
}

.review-more {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 72px;
  height: 72px;
  border-radius: 10px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 14px;
}

.review-pager {
  display: flex;
  justify-content: center;
  margin-top: var(--space-3);
}

.review-pager :deep(.el-pager li),
.review-pager :deep(.btn-prev),
.review-pager :deep(.btn-next) {
  border-radius: 8px;
}

.details-text {
  font-size: 14px;
  line-height: 1.7;
  color: var(--color-label);
  white-space: pre-wrap;
}

.empty-panel {
  padding: 48px 0;
}

/* 弹层 */
:deep(.el-dialog) {
  border-radius: 20px;
}

:deep(.el-dialog__title) {
  font-size: 17px;
  font-weight: 600;
}

.instance-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: 12px 0;
  border-bottom: 1px solid var(--color-separator);
}

.instance-row:last-child {
  border-bottom: none;
}

.instance-top {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.instance-leader {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-label);
}

.instance-tag {
  padding: 2px 8px;
  border-radius: 6px;
  background: rgba(255, 149, 0, 0.16);
  color: #c86a00;
  font-size: 12px;
}

.instance-meta {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.instance-join {
  height: 34px;
  padding: 0 14px;
  border: none;
  border-radius: 10px;
  background: var(--color-brand);
  color: #fff;
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.instance-empty {
  padding: var(--space-6) 0;
  text-align: center;
  color: var(--color-label-secondary);
  font-size: 14px;
}

.groupon-dialog {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.dialog-summary {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.dialog-label {
  font-size: 14px;
  color: var(--color-label-secondary);
}

.dialog-price {
  font-size: 24px;
  font-weight: 700;
  color: var(--color-brand);
}

.dialog-desc {
  font-size: 13px;
  color: var(--color-label-secondary);
}

.dialog-row {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.dialog-link {
  font-size: 14px;
  color: var(--color-brand);
}

.dialog-total {
  text-align: right;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.dialog-total span {
  font-size: 20px;
  font-weight: 700;
  color: var(--color-brand);
}

/* 骨架 */
.skeleton-panel {
  padding: var(--space-5);
}

.skeleton-grid {
  display: flex;
  gap: var(--space-6);
}

.skeleton-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.sk {
  background: #ececf1;
  border-radius: 10px;
  animation: pulse 1.4s ease-in-out infinite;
}

.sk-image {
  width: 44%;
  aspect-ratio: 1 / 1;
  border-radius: var(--radius-card);
}

.sk-line {
  height: 14px;
}

.sk-price {
  width: 50%;
  height: 48px;
}

.sk-button {
  width: 220px;
  height: 44px;
}

.w40 {
  width: 40%;
}

.w50 {
  width: 50%;
}

.w70 {
  width: 70%;
}

.w80 {
  width: 80%;
}


@media (max-width: 900px) {
  .product-detail-page {
    padding-bottom: 96px;
  }

  .product-panel {
    padding: var(--space-4);
  }

  .product-main {
    flex-direction: column;
    gap: var(--space-4);
  }

  .gallery {
    width: 100%;
  }

  .title {
    font-size: 20px;
  }

  .price {
    font-size: 26px;
  }

  .actions {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: 90;
    flex-wrap: nowrap;
    margin: 0;
    padding: 10px var(--space-4) calc(10px + env(safe-area-inset-bottom));
    background: rgba(255, 255, 255, 0.92);
    backdrop-filter: saturate(180%) blur(20px);
    -webkit-backdrop-filter: saturate(180%) blur(20px);
    border-top: 1px solid var(--color-separator);
  }

  .favorite-btn {
    width: 44px;
    padding: 0;
  }

  .favorite-text {
    display: none;
  }

  .add-cart-btn {
    min-width: 0;
  }

  .cart-page-btn {
    padding: 0 12px;
    font-size: 14px;
  }

  .skeleton-grid {
    flex-direction: column;
  }

  .sk-image {
    width: 100%;
  }

  .groupon-actions {
    width: 100%;
    margin-left: 0;
  }

  .groupon-join,
  .groupon-start {
    flex: 1;
  }
}
</style>
