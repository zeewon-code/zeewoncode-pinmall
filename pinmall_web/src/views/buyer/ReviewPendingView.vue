<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getUnreviewedOrders, addReview } from '@/api/review'
import ImageUploader from '@/components/ImageUploader.vue'

const loading = ref(false)
const orders = ref([])
const total = ref(0)
const brokenImages = ref(new Set())
const pageSize = 5

const dialogVisible = ref(false)
const submitting = ref(false)
const current = ref(null)
const form = ref({ rating: 5, content: '', images: [] })

const page = ref(1)

async function fetchOrders() {
  loading.value = true
  try {
    const data = await getUnreviewedOrders({ page: page.value, size: pageSize })
    orders.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    orders.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

fetchOrders()

function handlePageChange(current) {
  page.value = current
  fetchOrders()
}

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function markBroken(id) {
  brokenImages.value.add(id)
}

function openDialog(order, item) {
  current.value = { order, item }
  form.value = { rating: 5, content: '', images: [] }
  dialogVisible.value = true
}

async function submitReview() {
  if (!form.value.rating) {
    ElMessage.warning('请选择评分')
    return
  }
  const content = (form.value.content || '').trim()
  if (!content) {
    ElMessage.warning('请输入评价内容')
    return
  }
  if (/\s/.test(content)) {
    ElMessage.warning('评价内容不能包含空格或换行')
    return
  }
  submitting.value = true
  try {
    await addReview({
      orderId: current.value.order.id,
      orderItemId: current.value.item.id,
      rating: form.value.rating,
      content,
      images: form.value.images
    })
    ElMessage.success('评价发布成功')
    dialogVisible.value = false
    orders.value = orders.value.filter((order) => order.id !== current.value.order.id)
    total.value = Math.max(total.value - 1, 0)
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="review-pending-page">
    <header class="page-head">
      <div class="head-left">
        <h1>待评价</h1>
        <p class="page-subtitle">{{ total ? `共 ${total} 笔订单` : '评价已完成的订单' }}</p>
      </div>
    </header>

    <router-link to="/orders" class="back-link">
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
      我的订单
    </router-link>

    <div v-if="loading" class="loading-wrap">
      <div v-for="n in 2" :key="n" class="panel review-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-item" />
        <div class="sk sk-line w30" />
      </div>
    </div>

    <div v-else-if="orders.length" class="review-list">
      <article
        v-for="(order, index) in orders"
        :key="order.id"
        class="panel review-card"
        :style="{ animationDelay: `${index * 30}ms` }"
      >
        <div class="card-head">
          <span class="order-no">订单号 {{ order.orderNo }}</span>
          <span class="order-date">{{ formatDate(order.createAt) }}</span>
        </div>

        <div class="card-items">
          <div v-for="item in order.items || []" :key="item.id" class="review-item">
            <div class="item-thumb">
              <img
                v-if="item.image && !brokenImages.has(item.id)"
                :src="item.image"
                :alt="item.title"
                @error="markBroken(item.id)"
              />
              <span v-else class="thumb-empty">暂无图片</span>
            </div>
            <div class="item-info">
              <span class="item-title">{{ item.title }}</span>
              <span class="item-specs">{{ item.specs || '默认规格' }}</span>
            </div>
            <span class="item-qty">× {{ item.quantity }}</span>
            <button type="button" class="btn btn-primary" @click="openDialog(order, item)">
              评价
            </button>
          </div>
        </div>
      </article>

      <div class="pager">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :page-size="pageSize"
          :current-page="page"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <div v-else class="panel empty-panel">
      <el-empty description="暂无待评价订单">
        <router-link to="/orders">
          <el-button type="danger" round>查看我的订单</el-button>
        </router-link>
      </el-empty>
    </div>

    <el-dialog v-model="dialogVisible" title="发表评价" width="480px">
      <div v-if="current" class="review-dialog">
        <div class="dialog-product">
          <div class="item-thumb">
            <img
              v-if="current.item.image && !brokenImages.has(current.item.id)"
              :src="current.item.image"
              :alt="current.item.title"
              @error="markBroken(current.item.id)"
            />
            <span v-else class="thumb-empty">暂无图片</span>
          </div>
          <div class="item-info">
            <span class="item-title">{{ current.item.title }}</span>
            <span class="item-specs">{{ current.item.specs || '默认规格' }}</span>
          </div>
        </div>

        <div class="dialog-row">
          <span class="dialog-label">评分</span>
          <el-rate
            v-model="form.rating"
            show-text
            :texts="['极差', '较差', '一般', '满意', '超赞']"
          />
        </div>

        <div class="dialog-row">
          <span class="dialog-label">评价内容</span>
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="说说这件商品的使用感受，内容不能包含空格或换行"
          />
        </div>

        <div class="dialog-row">
          <span class="dialog-label">图片</span>
          <ImageUploader v-model="form.images" scene="review" :limit="3" multiple />
        </div>
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="submitReview">
          发布评价
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.review-pending-page {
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

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 36px;
  margin-top: var(--space-2);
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

.loading-wrap,
.review-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.review-card {
  padding: var(--space-4) var(--space-5);
  animation: rise var(--motion-base) var(--ease-out) backwards;
}

.card-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  padding-bottom: var(--space-3);
  margin-bottom: var(--space-2);
  border-bottom: 1px solid var(--color-separator);
}

.order-no {
  font-size: 13px;
  color: var(--color-label);
  font-variant-numeric: tabular-nums;
}

.order-date {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.card-items {
  display: flex;
  flex-direction: column;
}

.review-item {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) 0;
  border-bottom: 1px solid var(--color-separator);
}

.review-item:last-child {
  border-bottom: none;
}

.item-thumb {
  width: 64px;
  height: 64px;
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
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  color: var(--color-label-tertiary);
  font-size: 11px;
  background: #f7f7fa;
}

.item-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.item-title {
  font-size: 14px;
  color: var(--color-label);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-specs {
  align-self: flex-start;
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--color-bg);
  color: var(--color-label-secondary);
  font-size: 12px;
}

.item-qty {
  flex-shrink: 0;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.btn {
  height: 34px;
  padding: 0 16px;
  border: none;
  border-radius: var(--radius-pill);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out);
}

.btn-primary {
  background: var(--color-brand);
  color: #fff;
  font-weight: 600;
}

.btn-primary:hover {
  opacity: 0.9;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: var(--space-2);
}

.pager :deep(.el-pager li),
.pager :deep(.btn-prev),
.pager :deep(.btn-next) {
  border-radius: 8px;
}

.pager :deep(.el-pager li.is-active) {
  background: var(--color-brand);
  color: #fff;
}

.empty-panel {
  margin-top: var(--space-4);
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

:deep(.el-textarea__inner) {
  border-radius: 12px;
  background: var(--color-bg);
  box-shadow: none;
}

:deep(.el-rate__icon) {
  font-size: 22px;
}

.review-dialog {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.dialog-product {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-3);
  border-radius: 14px;
  background: var(--color-bg);
}

.dialog-row {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.dialog-label {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-label);
}

.skeleton-card {
  animation: none;
}

.sk {
  background: #ececf1;
  border-radius: 8px;
  animation: pulse 1.4s ease-in-out infinite;
}

.sk-line {
  height: 12px;
  margin-bottom: var(--space-3);
}

.sk-item {
  height: 64px;
  margin-bottom: var(--space-2);
  border-radius: 12px;
}

.w40 {
  width: 40%;
}

.w30 {
  width: 30%;
}

@keyframes rise {
  from {
    opacity: 0;
    transform: translateY(8px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@keyframes pulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.55;
  }
}

@media (max-width: 768px) {
  .page-head h1 {
    font-size: 28px;
  }

  .review-card {
    padding: var(--space-3) var(--space-4);
  }

  .item-qty {
    margin-left: auto;
  }
}
</style>
