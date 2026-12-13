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
    <header class="page-head">
      <div class="head-left">
        <h1>限时秒杀</h1>
        <p class="page-subtitle">限时直降 · 抢完即止 · 正品保障</p>
      </div>
      <div class="server-clock">
        <span class="clock-label">当前时间</span>
        <span class="clock-value">{{ formatClock(serverNow) }}</span>
      </div>
    </header>

    <div v-if="loading" class="loading-list">
      <div v-for="n in 3" :key="n" class="panel skeleton-card" />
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
              <p class="sku-specs">{{ sku.specs || '默认规格' }}</p>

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

    <section v-if="activities.length" class="panel notice">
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
          <span class="result-icon success">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
          </span>
          <h3>恭喜，抢购成功</h3>
          <p class="result-desc">{{ resultSku?.title }}</p>
          <p class="result-desc">订单号 {{ result.orderId }}</p>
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

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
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

.server-clock {
  display: flex;
  align-items: baseline;
  gap: var(--space-2);
  padding: 8px 14px;
  border-radius: var(--radius-pill);
  background: var(--color-surface);
}

.clock-label {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.clock-value {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-label);
  font-variant-numeric: tabular-nums;
}

.panel {
  background: var(--color-surface);
  border-radius: var(--radius-card);
}

.loading-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin-top: var(--space-4);
}

.activity {
  margin-top: var(--space-5);
}

.activity-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
  margin-bottom: var(--space-3);
}

.activity-title-wrap {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.activity-title-wrap h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.2px;
  color: var(--color-label);
}

.phase {
  padding: 2px 10px;
  border-radius: var(--radius-pill);
  font-size: 12px;
  font-weight: 600;
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.phase-ONGOING {
  background: rgba(255, 59, 48, 0.1);
  color: var(--color-brand);
}

.phase-NOT_STARTED {
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
}

.activity-meta {
  display: flex;
  align-items: baseline;
  gap: var(--space-3);
  flex-wrap: wrap;
}

.time-range {
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.countdown {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.countdown b {
  margin-left: 4px;
  font-size: 15px;
  color: var(--color-brand);
  font-variant-numeric: tabular-nums;
}

.sku-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-3);
}

.sku-card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border-radius: var(--radius-card);
  background: var(--color-surface);
  animation: rise var(--motion-base) var(--ease-out) backwards;
  transition: transform var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) var(--ease-out);
}

.sku-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.08);
}

.sku-card.is-over {
  opacity: 0.72;
}

.thumb {
  position: relative;
  aspect-ratio: 1 / 1;
  background: var(--color-bg);
  overflow: hidden;
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.save-badge {
  position: absolute;
  top: 8px;
  left: 8px;
  padding: 3px 8px;
  border-radius: 8px;
  background: rgba(255, 149, 0, 0.92);
  color: #fff;
  font-size: 11px;
  font-weight: 600;
}

.sold-mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(0, 0, 0, 0.45);
  color: #fff;
  font-size: 16px;
  font-weight: 600;
}

.sku-body {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 12px;
  flex: 1;
}

.sku-title {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  line-height: 1.4;
  color: var(--color-label);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 39px;
}

.sku-specs {
  margin: 0;
  font-size: 12px;
  color: var(--color-label-secondary);
}

.price-line {
  display: flex;
  align-items: baseline;
  gap: 6px;
  flex-wrap: wrap;
}

.seckill-price {
  font-size: 22px;
  font-weight: 700;
  color: var(--color-brand);
  letter-spacing: -0.5px;
}

.seckill-price i {
  font-style: normal;
  font-size: 13px;
  margin-right: 1px;
}

.original-price {
  font-size: 12px;
  color: var(--color-label-tertiary);
  text-decoration: line-through;
}

.discount {
  padding: 1px 6px;
  border-radius: 6px;
  background: rgba(255, 149, 0, 0.14);
  color: #c86a00;
  font-size: 11px;
}

.stock-line {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.stock-bar {
  height: 6px;
  border-radius: var(--radius-pill);
  background: var(--color-bg);
  overflow: hidden;
}

.stock-inner {
  height: 100%;
  border-radius: var(--radius-pill);
  background: var(--color-brand);
  transition: width var(--motion-base) var(--ease-out);
}

.stock-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--color-label-secondary);
}

.stock-left.low {
  color: var(--color-brand);
  font-weight: 600;
}

.limit-text {
  font-size: 11px;
  color: var(--color-label-tertiary);
}

.buy-btn {
  height: 40px;
  margin-top: auto;
  border: none;
  border-radius: 12px;
  background: var(--color-brand);
  color: #fff;
  font-family: inherit;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity var(--motion-fast) var(--ease-out);
}

.buy-btn:hover:not(:disabled) {
  opacity: 0.9;
}

.buy-btn.disabled,
.buy-btn:disabled {
  background: var(--color-bg);
  color: var(--color-label-tertiary);
  cursor: not-allowed;
}

.notice {
  margin-top: var(--space-5);
  padding: var(--space-5);
}

.notice h2 {
  margin: 0 0 var(--space-3);
  font-size: 17px;
  font-weight: 700;
  color: var(--color-label);
}

.notice ul {
  margin: 0;
  padding-left: 18px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.notice li {
  font-size: 13px;
  line-height: 1.6;
  color: var(--color-label-secondary);
}

.empty-panel {
  margin-top: var(--space-4);
  padding: 48px 0;
}

.skeleton-card {
  height: 120px;
  animation: pulse 1.4s ease-in-out infinite;
}

/* 弹层 */
:deep(.el-dialog) {
  border-radius: 20px;
}

:deep(.el-dialog__title) {
  font-size: 17px;
  font-weight: 600;
}

.result-panel {
  text-align: center;
  padding: var(--space-3) 0;
}

.result-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 60px;
  height: 60px;
  margin-bottom: var(--space-3);
  border-radius: 50%;
  font-size: 26px;
  font-weight: 700;
}

.result-icon.success {
  background: rgba(52, 199, 89, 0.14);
  color: #34c759;
}

.result-icon.success svg {
  width: 28px;
  height: 28px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.6;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.result-icon.failed {
  background: var(--color-brand-tint);
  color: var(--color-brand);
}

.result-icon.queued {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.result-panel h3 {
  margin: 0 0 var(--space-2);
  font-size: 18px;
  font-weight: 700;
  color: var(--color-label);
}

.result-desc {
  margin: 4px 0 0;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.result-tip {
  margin: var(--space-3) 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--color-label-tertiary);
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

@media (max-width: 1024px) {
  .sku-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .page-head h1 {
    font-size: 28px;
  }

  .server-clock {
    width: 100%;
    justify-content: space-between;
  }

  .sku-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .notice {
    padding: var(--space-4);
  }
}
</style>
