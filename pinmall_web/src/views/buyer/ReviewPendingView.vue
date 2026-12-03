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
    <div class="page-head">
      <div class="head-left">
        <h1>待评价</h1>
        <span v-if="total" class="head-count">共 {{ total }} 笔订单</span>
      </div>
      <router-link to="/orders" class="back-link">← 返回我的订单</router-link>
    </div>

    <div v-if="loading" class="loading-wrap">
      <div v-for="n in 2" :key="n" class="panel review-card skeleton-card">
        <div class="sk sk-line w40" />
        <div class="sk sk-item" />
        <div class="sk sk-line w30" />
      </div>
    </div>

    <div v-else-if="orders.length" class="review-list">
      <div v-for="order in orders" :key="order.id" class="panel review-card">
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
      </div>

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
          <el-rate v-model="form.rating" show-text :texts="['极差', '较差', '一般', '满意', '超赞']" />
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

.back-link {
  font-size: 13px;
  color: #e02e24;
}

.back-link:hover {
  text-decoration: underline;
}

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.review-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.review-card {
  overflow: hidden;
}

.card-head {
  display: flex;
  align-items: baseline;
  gap: 14px;
  padding: 13px 20px;
  background: #fffbfa;
  border-bottom: 1px dashed #f0f0f0;
  flex-wrap: wrap;
}

.order-no {
  font-size: 13px;
  color: #555;
  font-weight: 500;
}

.order-date {
  font-size: 12px;
  color: #a8abb2;
}

.card-items {
  padding: 6px 20px;
}

.review-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 0;
}

.review-item + .review-item {
  border-top: 1px solid #f8f8f8;
}

.item-thumb {
  width: 64px;
  height: 64px;
  flex-shrink: 0;
  border-radius: 9px;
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
  font-size: 11px;
  background: linear-gradient(135deg, #fafbfc, #f2f3f5);
}

.item-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
}

.item-title {
  max-width: 100%;
  font-size: 14px;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-specs {
  padding: 2px 8px;
  border-radius: 5px;
  background: #f7f8fa;
  color: #909399;
  font-size: 12px;
}

.item-qty {
  flex-shrink: 0;
  font-size: 13px;
  color: #a8abb2;
}

.btn {
  height: 32px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid transparent;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
  white-space: nowrap;
}

.btn-primary {
  border: none;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-weight: 500;
  box-shadow: 0 6px 14px rgba(224, 46, 36, 0.22);
}

.btn-primary:hover {
  transform: translateY(-1px);
  box-shadow: 0 9px 18px rgba(224, 46, 36, 0.28);
}

.empty-panel {
  padding: 48px 0;
}

.pager {
  margin-top: 20px;
  display: flex;
  justify-content: center;
}

.review-dialog {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.dialog-product {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #fafbfc;
}

.dialog-product .item-thumb {
  width: 52px;
  height: 52px;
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

.loading-wrap {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.skeleton-card {
  padding: 20px;
}

.sk {
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

.sk-line {
  height: 14px;
  border-radius: 7px;
  margin-bottom: 16px;
}

.sk-item {
  height: 64px;
  border-radius: 9px;
  margin-bottom: 16px;
}

.w40 {
  width: 40%;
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
  .card-head,
  .card-items {
    padding-left: 14px;
    padding-right: 14px;
  }

  .item-thumb {
    width: 54px;
    height: 54px;
  }
}
</style>
