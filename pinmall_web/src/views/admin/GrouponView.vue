<script setup>
import { onMounted, ref } from 'vue'
import { getAdminGroupons } from '@/api/admin/groupon'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)

function formatDate(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(0, 16)
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getAdminGroupons({ page: page.value, size: size.value })
    list.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

onMounted(fetchList)
</script>

<template>
  <div class="admin-groupons">
    <div class="page-head">
      <div class="head-left">
        <h1>拼团监控</h1>
        <span v-if="total" class="head-count">共 {{ total }} 个活动</span>
      </div>
    </div>

    <div class="panel table-panel">
      <el-table v-loading="loading" :data="list" style="width: 100%">
        <el-table-column prop="title" label="商品" min-width="180" />

        <el-table-column label="活动编号" width="100">
          <template #default="{ row }">{{ row.id }}</template>
        </el-table-column>

        <el-table-column label="拼团价" width="110">
          <template #default="{ row }">
            <span class="group-price">¥{{ row.groupPrice }}</span>
          </template>
        </el-table-column>

        <el-table-column label="成团人数" width="100">
          <template #default="{ row }">{{ row.targetCount }} 人</template>
        </el-table-column>

        <el-table-column label="活动时间" min-width="220">
          <template #default="{ row }">
            <div class="time-cell">
              <span>{{ formatDate(row.startTime) }}</span>
              <span class="time-sep">至</span>
              <span>{{ formatDate(row.endTime) }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="拼团数据" min-width="210">
          <template #default="{ row }">
            <div class="count-cell">
              <span class="count-chip running">进行中 {{ row.runningCount ?? 0 }}</span>
              <span class="count-chip success">成功 {{ row.successCount ?? 0 }}</span>
              <span class="count-chip fail">失败 {{ row.failCount ?? 0 }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="tag" :class="row.status === 1 ? 'on' : 'off'">
              {{ row.status === 1 ? '启用中' : '已停用' }}
            </span>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无拼团活动" :image-size="70" />
        </template>
      </el-table>

      <div v-if="total > 0" class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="size"
          :current-page="page"
          @current-change="handlePageChange"
        />
      </div>
    </div>
  </div>
</template>

<style scoped>
.admin-groupons {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 16px;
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

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.table-panel {
  padding: 10px 16px 16px;
}

.group-price {
  font-weight: 600;
  color: var(--color-brand);
}

.time-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #666;
  flex-wrap: wrap;
}

.time-sep {
  color: var(--color-label-tertiary);
}

.count-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.count-chip {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
}

.count-chip.running {
  background: var(--color-info-tint);
  color: var(--color-info);
}

.count-chip.success {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.count-chip.fail {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.tag {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
}

.tag.on {
  background: var(--color-success-tint);
  color: var(--color-success);
}

.tag.off {
  background: var(--color-bg);
  color: var(--color-label-secondary);
}

.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
