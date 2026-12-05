<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  getSeckillActivities,
  submitSeckill,
  getSeckillResult
} from '@/api/seckill'

const router = useRouter()

const loading = ref(false)
const activities = ref([])
const now = ref(Date.now())
const clockOffset = ref(0)
const buyingSkuId = ref(null)
const resultVisible = ref(false)
const result = ref(null)
const resultSku = ref(null)
const polling = ref(false)

let clockTimer = null

const phaseText = {
  ONGOING: '进行中',
  NOT_STARTED: '即将开始',
  ENDED: '已结束',
  DISABLED: '已停用'
}

const serverNow = computed(() => now.value + clockOffset.value)

function syncServerTime(serverTime) {
  if (!serverTime) return
  const server = new Date(serverTime).getTime()
  if (Number.isFinite(server)) {
    clockOffset.value = server - Date.now()
  }
}

function activityPhase(activity) {
  if (activity.status !== 1) return 'DISABLED'
  const current = serverNow.value
  const start = new Date(activity.startTime).getTime()
  const end = new Date(activity.endTime).getTime()
  if (current < start) return 'NOT_STARTED'
  if (current > end) return 'ENDED'
  return 'ONGOING'
}

function countdown(activity) {
  const phase = activityPhase(activity)
  if (phase === 'ONGOING') {
    return { label: '距结束', text: formatRemain(new Date(activity.endTime).getTime() - serverNow.value) }
  }
  if (phase === 'NOT_STARTED') {
    return { label: '距开始', text: formatRemain(new Date(activity.startTime).getTime() - serverNow.value) }
  }
  return { label: '', text: '' }
}

function formatRemain(ms) {
  if (ms <= 0) return '00:00:00'
  const total = Math.floor(ms / 1000)
  const days = Math.floor(total / 86400)
  const hours = Math.floor((total % 86400) / 3600)
  const minutes = Math.floor((total % 3600) / 60)
  const seconds = total % 60
  const pad = (num) => String(num).padStart(2, '0')
  const clock = `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`
  return days > 0 ? `${days}天 ${clock}` : clock
}

function formatClock(ms) {
  const date = new Date(ms)
  const pad = (num) => String(num).padStart(2, '0')
  return `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function formatDateTime(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

function formatPrice(value) {
  const number = Number(value)
  if (!Number.isFinite(number)) return value ?? '-'
  return number.toFixed(2)
}

function discountText(sku) {
  const original = Number(sku.originalPrice)
  const current = Number(sku.seckillPrice)
  if (!original || !current || original <= current) return ''
  return `${((current / original) * 10).toFixed(1)} 折`
}

function stockPercent(sku) {
  const total = Number(sku.totalStock)
  const sold = Number(sku.soldCount)
  if (!total || total <= 0) return 0
  return Math.min(100, Math.max(0, Math.round((sold / total) * 100)))
}

function savingAmount(sku) {
  const original = Number(sku.originalPrice)
  const current = Number(sku.seckillPrice)
  if (!original || !current || original <= current) return ''
  return (original - current).toFixed(2)
}

function stockText(sku) {
  const stock = Number(sku.stock)
  if (!Number.isFinite(stock) || stock <= 0) return '已抢光'
  return stock <= 10 ? `仅剩 ${stock} 件` : `剩余 ${stock} 件`
}

function stockTextClass(sku) {
  return Number(sku.stock) <= 10 ? 'low' : ''
}

function buyDisabled(activity, sku) {
  return activityPhase(activity) !== 'ONGOING' || Number(sku.stock) <= 0
}

function buyText(activity, sku) {
  if (buyingSkuId.value === sku.seckillSkuId) return '抢购中…'
  const phase = activityPhase(activity)
  if (phase === 'NOT_STARTED') return '即将开抢'
  if (phase === 'ENDED') return '已结束'
  if (phase === 'DISABLED') return '已停用'
  if (Number(sku.stock) <= 0) return '已抢光'
  return '立即抢购'
}

function newRequestId() {
  if (window.crypto?.randomUUID) {
    return window.crypto.randomUUID().replace(/-/g, '')
  }
  return `${Date.now()}${Math.random().toString(16).slice(2, 12)}`
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

async function pollResult(requestId) {
  for (let i = 0; i < 20; i += 1) {
    const data = await getSeckillResult(requestId)
    if (data && data.status !== 'QUEUED') {
      return data
    }
    await sleep(500)
  }
  return { requestId, status: 'QUEUED' }
}

async function handleBuy(activity, sku) {
  if (buyingSkuId.value || buyDisabled(activity, sku)) return

  buyingSkuId.value = sku.seckillSkuId
  const requestId = newRequestId()
  try {
    const created = await submitSeckill({
      seckillSkuId: sku.seckillSkuId,
      requestId
    })
    let finalResult = created
    if (!finalResult || finalResult.status === 'QUEUED') {
      finalResult = await pollResult(requestId)
    }
    resultSku.value = sku
    result.value = finalResult
    resultVisible.value = true
    if (finalResult.status === 'SUCCESS') {
      ElMessage.success('抢购成功，请尽快支付')
      await fetchActivities()
    }
  } catch (e) {
    // 业务错误提示由请求拦截器统一处理
  } finally {
    buyingSkuId.value = null
  }
}

async function refreshResult() {
  if (!result.value?.requestId || polling.value) return
  polling.value = true
  try {
    const data = await pollResult(result.value.requestId)
    result.value = { ...result.value, ...data }
    if (data.status === 'SUCCESS') {
      await fetchActivities()
    }
  } catch (e) {
    // 拦截器已提示
  } finally {
    polling.value = false
  }
}

async function fetchActivities() {
  loading.value = true
  try {
    const data = await getSeckillActivities()
    activities.value = data || []
    const firstWithServerTime = activities.value.find((item) => item.serverTime)
    if (firstWithServerTime) {
      syncServerTime(firstWithServerTime.serverTime)
    }
  } catch (e) {
    activities.value = []
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchActivities()
  clockTimer = setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  if (clockTimer) clearInterval(clockTimer)
})
</script>

<template>
  <div class="seckill-page">
    <section class="hero">
      <div class="hero-copy">
        <p class="eyebrow">限时秒杀</p>
        <h1>限时直降，先到先得</h1>
        <p class="sub">精选好物限时特惠 · 抢完即止 · 正品保障</p>
      </div>
      <div class="hero-clock">
        <span class="clock-label">当前时间</span>
        <span class="clock-value">{{ formatClock(serverNow) }}</span>
      </div>
    </section>

    <div v-if="loading" class="panel loading-panel">
      <div v-for="n in 3" :key="n" class="skeleton-row" />
    </div>

    <template v-else-if="activities.length">
      <section v-for="activity in activities" :key="activity.id" class="activity">
        <header class="activity-head">
          <div class="activity-title-wrap">
            <h2>{{ activity.title }}</h2>
            <span class="phase" :class="`phase-${activityPhase(activity)}`">
              {{ phaseText[activityPhase(activity)] }}
            </span>
          </div>
          <div class="activity-meta">
            <span class="time-range">
              {{ formatDateTime(activity.startTime) }} ~ {{ formatDateTime(activity.endTime) }}
            </span>
            <span v-if="countdown(activity).text" class="countdown">
              {{ countdown(activity).label }}
              <b>{{ countdown(activity).text }}</b>
            </span>
          </div>
        </header>

        <div class="sku-grid">
          <article
            v-for="sku in activity.skus"
            :key="sku.seckillSkuId"
            class="sku-card"
            :class="{ 'is-over': Number(sku.stock) <= 0 }"
          >
            <div class="thumb">
              <img :src="sku.image" :alt="sku.title" />
              <span v-if="savingAmount(sku)" class="save-badge">
                立省 ¥{{ savingAmount(sku) }}
              </span>
              <span v-if="Number(sku.stock) <= 0" class="sold-mask">已抢光</span>
            </div>

            <div class="sku-body">
              <h3 class="sku-title">{{ sku.title }}</h3>
              <p class="sku-specs">规格：{{ sku.specs || '默认规格' }}</p>

              <div class="price-line">
                <span class="seckill-price"><i>¥</i>{{ formatPrice(sku.seckillPrice) }}</span>
                <span class="original-price">¥{{ formatPrice(sku.originalPrice) }}</span>
                <span v-if="discountText(sku)" class="discount">{{ discountText(sku) }}</span>
              </div>

              <div class="stock-line">
                <div class="stock-bar">
                  <div class="stock-inner" :style="{ width: `${stockPercent(sku)}%` }" />
                </div>
                <div class="stock-meta">
                  <span>已抢 {{ sku.soldCount }} 件</span>
                  <span class="stock-left" :class="stockTextClass(sku)">
                    {{ stockText(sku) }}
                  </span>
                </div>
                <span class="limit-text">每人限购 {{ sku.perUserLimit }} 件</span>
              </div>

              <button
                type="button"
                class="buy-btn"
                :class="{ disabled: buyDisabled(activity, sku) || buyingSkuId }"
                :disabled="!!buyingSkuId || buyDisabled(activity, sku)"
                @click="handleBuy(activity, sku)"
              >
                {{ buyText(activity, sku) }}
              </button>
            </div>
          </article>
        </div>
      </section>
    </template>

    <div v-else class="panel empty-panel">
      <el-empty description="暂无秒杀活动">
        <el-button type="danger" round @click="router.push('/products')">去逛逛商品</el-button>
      </el-empty>
    </div>

    <section v-if="activities.length" class="notice">
      <h2>秒杀须知</h2>
      <ul>
        <li>秒杀商品数量有限，先到先得，抢完即止。</li>
        <li>同一账号每件秒杀商品的限购数量以商品卡片为准。</li>
        <li>抢购成功后请在 15 分钟内完成支付，超时订单将自动取消，名额将释放给其他用户。</li>
      </ul>
    </section>

    <el-dialog v-model="resultVisible" title="抢购结果" width="420px" append-to-body>
      <div v-if="result" class="result-panel">
        <div v-if="result.status === 'SUCCESS'" class="result-success">
          <span class="result-icon success">✓</span>
          <h3>恭喜，抢购成功</h3>
          <p class="result-desc">{{ resultSku?.title }}</p>
          <p class="result-desc">订单号：{{ result.orderId }}</p>
          <p class="result-tip">请在 15 分钟内完成支付，超时订单将自动取消，名额将释放给其他用户</p>
        </div>

        <div v-else-if="result.status === 'FAILED'" class="result-failed">
          <span class="result-icon failed">!</span>
          <h3>很遗憾，抢购失败</h3>
          <p class="result-desc">{{ result.failReason || '库存不足或不符合参与条件' }}</p>
        </div>

        <div v-else class="result-queued">
          <span class="result-icon queued">…</span>
          <h3>排队处理中</h3>
          <p class="result-desc">系统正在为你创建订单，请稍后查看结果</p>
        </div>
      </div>

      <template #footer>
        <template v-if="result?.status === 'SUCCESS'">
          <el-button @click="resultVisible = false">继续逛逛</el-button>
          <el-button type="danger" @click="router.push(`/orders/${result.orderId}`)">
            去支付
          </el-button>
        </template>
        <template v-else-if="result?.status === 'QUEUED'">
          <el-button @click="resultVisible = false">关闭</el-button>
          <el-button type="danger" :loading="polling" @click="refreshResult">刷新结果</el-button>
        </template>
        <template v-else>
          <el-button type="danger" @click="resultVisible = false">我知道了</el-button>
        </template>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.seckill-page {
  width: 100%;
}

.hero {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 28px 32px;
  margin-bottom: 22px;
  border-radius: 18px;
  background: linear-gradient(120deg, #ff7a45, #e02e24 65%, #c81e14);
  color: #fff;
  box-shadow: 0 14px 30px rgba(224, 46, 36, 0.24);
}

.hero::after {
  content: '';
  position: absolute;
  top: -90px;
  right: -50px;
  width: 260px;
  height: 260px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.12);
  pointer-events: none;
}

.hero-copy,
.hero-clock {
  position: relative;
  z-index: 1;
}

.eyebrow {
  margin: 0;
  font-size: 12px;
  letter-spacing: 3px;
  opacity: 0.85;
}

.hero-copy h1 {
  margin: 10px 0 0;
  font-size: 28px;
  letter-spacing: 1px;
}

.sub {
  margin: 10px 0 0;
  font-size: 13px;
  opacity: 0.9;
}

.hero-clock {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

.clock-label {
  font-size: 11px;
  letter-spacing: 2px;
  opacity: 0.8;
}

.clock-value {
  font-size: 26px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  letter-spacing: 2px;
}

.panel {
  background: #fff;
  border-radius: 16px;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.loading-panel {
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.skeleton-row {
  height: 90px;
  border-radius: 12px;
  background: linear-gradient(90deg, #f2f3f5 25%, #e9ebef 37%, #f2f3f5 63%);
  background-size: 400% 100%;
  animation: shimmer 1.3s infinite;
}

@keyframes shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

.activity {
  margin-bottom: 26px;
}

.activity-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 4px 4px 14px;
}

.activity-title-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
}

.activity-title-wrap h2 {
  margin: 0;
  font-size: 19px;
  color: #222;
}

.phase {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}

.phase-ONGOING {
  background: #fff1f0;
  color: #e02e24;
}

.phase-NOT_STARTED {
  background: #eef4ff;
  color: #2f6fed;
}

.phase-ENDED,
.phase-DISABLED {
  background: #f5f7fa;
  color: #909399;
}

.activity-meta {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 12px;
  color: #999;
}

.countdown b {
  color: #e02e24;
  font-variant-numeric: tabular-nums;
  font-size: 13px;
}

.sku-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.sku-card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
  transition: all 0.2s;
}

.sku-card:hover {
  transform: translateY(-3px);
  border-color: #ffd9d2;
  box-shadow: 0 14px 28px rgba(224, 46, 36, 0.12);
}

.thumb {
  position: relative;
  height: 180px;
  background: #f7f8fa;
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.save-badge {
  position: absolute;
  top: 10px;
  left: 10px;
  padding: 3px 8px;
  border-radius: 6px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  box-shadow: 0 4px 10px rgba(224, 46, 36, 0.28);
}

.sold-mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(17, 24, 39, 0.55);
  color: #fff;
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 2px;
}

.sku-body {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px 16px 16px;
}

.sku-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: #333;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
}

.sku-specs {
  margin: 0;
  font-size: 12px;
  color: #a8abb2;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.price-line {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.seckill-price {
  font-size: 24px;
  font-weight: 700;
  color: #e02e24;
  line-height: 1;
}

.seckill-price i {
  font-style: normal;
  font-size: 14px;
  margin-right: 2px;
}

.original-price {
  font-size: 12px;
  color: #b6bac2;
  text-decoration: line-through;
}

.discount {
  padding: 1px 6px;
  border-radius: 4px;
  background: #fff1f0;
  color: #e02e24;
  font-size: 11px;
  font-weight: 600;
}

.stock-line {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.stock-bar {
  height: 6px;
  border-radius: 999px;
  background: #f2f3f5;
  overflow: hidden;
}

.stock-inner {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #ff9a76, #e02e24);
  transition: width 0.4s;
}

.stock-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 11px;
  color: #999;
}

.stock-left {
  color: #1f9d63;
}

.stock-left.low {
  color: #e02e24;
  font-weight: 600;
}

.limit-text {
  font-size: 11px;
  color: #a8abb2;
}

.buy-btn {
  margin-top: 4px;
  height: 38px;
  border: none;
  border-radius: 999px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s;
}

.buy-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 8px 18px rgba(224, 46, 36, 0.3);
}

.buy-btn.disabled,
.buy-btn:disabled {
  background: #f2f3f5;
  color: #a8abb2;
  cursor: not-allowed;
  transform: none;
  box-shadow: none;
}

.empty-panel {
  padding: 56px 0;
}

.notice {
  margin-top: 8px;
  padding: 18px 22px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #f2f2f2;
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.notice h2 {
  margin: 0 0 8px;
  font-size: 15px;
  color: #333;
}

.notice ul {
  margin: 0;
  padding-left: 18px;
  color: #888;
  font-size: 12px;
  line-height: 1.9;
}

.result-panel {
  padding: 8px 4px 4px;
  text-align: center;
}

.result-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 54px;
  height: 54px;
  border-radius: 50%;
  font-size: 26px;
  font-weight: 700;
}

.result-icon.success {
  background: #edf9f1;
  color: #1f9d63;
}

.result-icon.failed {
  background: #fff1f0;
  color: #e02e24;
}

.result-icon.queued {
  background: #eef4ff;
  color: #2f6fed;
}

.result-panel h3 {
  margin: 14px 0 8px;
  font-size: 18px;
  color: #222;
}

.result-desc {
  margin: 4px 0;
  font-size: 13px;
  color: #666;
}

.result-tip {
  margin: 12px 0 0;
  padding: 8px 12px;
  border-radius: 8px;
  background: #fff7f0;
  color: #b26a3c;
  font-size: 12px;
}

@media (max-width: 992px) {
  .sku-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px;
  }

  .hero-clock {
    align-items: flex-start;
  }

  .activity-head {
    flex-direction: column;
    align-items: flex-start;
  }

  .sku-grid {
    grid-template-columns: 1fr;
  }
}
</style>
