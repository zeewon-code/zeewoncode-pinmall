<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCategories } from '@/api/spu'
import {
  getMerchantSpus,
  getMerchantSpuDetail,
  updateSpuStatus,
  updateSkuStock,
  updateSkuStatus,
  createSpu,
  updateSpu,
  deleteSpu,
  createSku,
  updateSku,
  deleteSku
} from '@/api/merchant/spu'
import ImageUploader from '@/components/ImageUploader.vue'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const status = ref(null)
const brokenImages = ref(new Set())

const drawerVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

const stockDialogVisible = ref(false)
const stockSaving = ref(false)
const stockSku = ref(null)
const stockValue = ref(0)

const statusTabs = [
  { label: '全部', value: null },
  { label: '在售', value: 1 },
  { label: '已下架', value: 0 }
]

const categories = ref([])
const spuDialogVisible = ref(false)
const spuDialogTitle = ref('发布商品')
const editingSpuId = ref(null)
const spuFormRef = ref()
const spuSaving = ref(false)
const spuForm = reactive({
  categoryId: null,
  title: '',
  subtitle: '',
  mainImage: '',
  images: [],
  details: '',
  freeShipping: 1,
  shippingFee: null,
  skus: [{ specs: '', price: null, stock: 1, image: '' }]
})

const spuRules = {
  categoryId: [{ required: true, message: '请选择商品分类', trigger: 'change' }],
  title: [
    { required: true, message: '请输入商品标题', trigger: 'blur' },
    { pattern: /^\S+$/, message: '标题不能包含空格', trigger: 'blur' },
    { max: 10, message: '标题最多 10 个字符', trigger: 'blur' }
  ],
  subtitle: [
    { pattern: /^\S+$/, message: '副标题不能包含空格', trigger: 'blur' },
    { max: 10, message: '副标题最多 10 个字符', trigger: 'blur' }
  ],
  shippingFee: [
    {
      validator: (rule, value, callback) => {
        if (Number(spuForm.freeShipping) === 1) return callback()
        const num = Number(value)
        if (!(num > 0)) return callback(new Error('请输入大于 0 的运费'))
        if (!/^\d+(\.\d{1,2})?$/.test(String(value))) {
          return callback(new Error('金额最多两位小数'))
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

const categoryProps = {
  value: 'id',
  label: 'name',
  children: 'children',
  emitPath: false
}

const skuDialogVisible = ref(false)
const skuEditMode = ref(false)
const editingSkuId = ref(null)
const skuFormRef = ref()
const skuSaving = ref(false)
const skuForm = reactive({ specs: '', price: null, stock: 1, image: '' })

const skuRules = {
  specs: [{ required: true, message: '请输入规格描述', trigger: 'blur' }],
  price: [
    { required: true, message: '请输入价格', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        const num = Number(value)
        if (!(num > 0)) return callback(new Error('价格必须大于 0'))
        if (!/^\d+(\.\d{1,2})?$/.test(String(value))) {
          return callback(new Error('金额最多两位小数'))
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  stock: [
    { required: true, message: '请输入库存', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (!Number.isInteger(Number(value)) || Number(value) < 1) {
          return callback(new Error('库存不能小于 1'))
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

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

function markBroken(id) {
  brokenImages.value.add(id)
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getMerchantSpus({
      page: page.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined,
      status: status.value ?? undefined
    })
    list.value = data?.records || []
    total.value = data?.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  fetchList()
}

function changeStatus(value) {
  if (status.value === value) return
  status.value = value
  page.value = 1
  fetchList()
}

function handlePageChange(current) {
  page.value = current
  fetchList()
}

async function toggleSpu(row) {
  const target = row.status === 1 ? 0 : 1
  if (target === 0) {
    try {
      await ElMessageBox.confirm('下架后买家将无法看到该商品，确定下架吗？', '提示', {
        type: 'warning'
      })
    } catch (e) {
      return
    }
  }
  try {
    await updateSpuStatus(row.id, target)
    ElMessage.success(target === 1 ? '商品已上架' : '商品已下架')
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function refreshDetail() {
  if (!detail.value) return
  try {
    detail.value = await getMerchantSpuDetail(detail.value.id)
  } catch (e) {
    drawerVisible.value = false
  }
}

async function openDetail(row) {
  drawerVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await getMerchantSpuDetail(row.id)
  } catch (e) {
    drawerVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

function openStockDialog(sku) {
  stockSku.value = sku
  stockValue.value = sku.stock ?? 0
  stockDialogVisible.value = true
}

async function saveStock() {
  if (stockSku.value == null) return
  stockSaving.value = true
  try {
    await updateSkuStock(stockSku.value.id, Number(stockValue.value))
    ElMessage.success('库存已更新')
    stockDialogVisible.value = false
    await refreshDetail()
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    stockSaving.value = false
  }
}

async function toggleSku(sku) {
  const target = sku.status === 1 ? 0 : 1
  try {
    await updateSkuStatus(sku.id, target)
    ElMessage.success(target === 1 ? '规格已开售' : '规格已禁售')
    await refreshDetail()
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

async function loadCategories() {
  if (categories.value.length) return
  try {
    categories.value = (await getCategories()) || []
  } catch (e) {
    categories.value = []
  }
}

function resetSpuForm() {
  Object.assign(spuForm, {
    categoryId: null,
    title: '',
    subtitle: '',
    mainImage: '',
    images: [],
    details: '',
    freeShipping: 1,
    shippingFee: null,
    skus: [{ specs: '', price: null, stock: 1, image: '' }]
  })
}

function openCreateSpu() {
  editingSpuId.value = null
  spuDialogTitle.value = '发布商品'
  resetSpuForm()
  loadCategories()
  spuDialogVisible.value = true
  nextTick(() => spuFormRef.value?.clearValidate())
}

async function openEditSpu(row) {
  editingSpuId.value = row.id
  spuDialogTitle.value = '编辑商品'
  resetSpuForm()
  loadCategories()
  spuDialogVisible.value = true
  try {
    const data = await getMerchantSpuDetail(row.id)
    Object.assign(spuForm, {
      categoryId: data.categoryId ?? row.categoryId ?? null,
      title: data.title || '',
      subtitle: data.subtitle || '',
      mainImage: data.mainImage || '',
      images: Array.isArray(data.images) ? data.images : [],
      details: data.details || '',
      freeShipping: data.freeShipping ?? 1,
      shippingFee: data.shippingFee != null ? Number(data.shippingFee) : null
    })
    // 回填后清除上一次打开弹窗遗留的校验提示
    nextTick(() => spuFormRef.value?.clearValidate())
  } catch (e) {
    spuDialogVisible.value = false
  }
}

function addSkuRow() {
  spuForm.skus.push({ specs: '', price: null, stock: 1, image: '' })
}

function removeSkuRow(index) {
  if (spuForm.skus.length <= 1) {
    ElMessage.warning('至少保留一条规格')
    return
  }
  spuForm.skus.splice(index, 1)
}

function normalizeSkus() {
  const result = []
  for (let i = 0; i < spuForm.skus.length; i += 1) {
    const sku = spuForm.skus[i]
    const specs = (sku.specs || '').trim()
    if (!specs) {
      ElMessage.warning(`第 ${i + 1} 条规格描述不能为空`)
      return null
    }
    if (!(Number(sku.price) > 0)) {
      ElMessage.warning(`第 ${i + 1} 条规格价格必须大于 0`)
      return null
    }
    if (!/^\d+(\.\d{1,2})?$/.test(String(sku.price))) {
      ElMessage.warning(`第 ${i + 1} 条规格金额最多两位小数`)
      return null
    }
    const stock = Number(sku.stock)
    if (!Number.isInteger(stock) || stock < 1) {
      ElMessage.warning(`第 ${i + 1} 条规格库存不能小于 1`)
      return null
    }
    result.push({
      specs,
      price: Number(sku.price),
      stock,
      image: (sku.image || '').trim() || undefined
    })
  }
  return result
}

async function submitSpu() {
  const valid = await spuFormRef.value.validate().catch(() => false)
  if (!valid) return

  const base = {
    categoryId: spuForm.categoryId,
    title: spuForm.title.trim(),
    subtitle: spuForm.subtitle.trim() || undefined,
    mainImage: spuForm.mainImage.trim() || undefined,
    images: spuForm.images,
    details: spuForm.details.trim() || undefined,
    freeShipping: Number(spuForm.freeShipping),
    shippingFee:
      Number(spuForm.freeShipping) === 1 ? 0 : Number(spuForm.shippingFee || 0)
  }

  spuSaving.value = true
  try {
    if (editingSpuId.value) {
      await updateSpu(editingSpuId.value, base)
      ElMessage.success('商品已更新')
    } else {
      const skus = normalizeSkus()
      if (!skus) return
      await createSpu({ ...base, skus })
      ElMessage.success('商品发布成功')
    }
    spuDialogVisible.value = false
    page.value = 1
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    spuSaving.value = false
  }
}

async function handleDeleteSpu(row) {
  try {
    await ElMessageBox.confirm(`确定删除商品「${row.title}」吗？删除后买家将无法看到。`, '提示', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  try {
    await deleteSpu(row.id)
    ElMessage.success('商品已删除')
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

function resetSkuForm() {
  Object.assign(skuForm, { specs: '', price: null, stock: 1, image: '' })
}

function openCreateSku() {
  skuEditMode.value = false
  editingSkuId.value = null
  resetSkuForm()
  skuDialogVisible.value = true
}

function openEditSku(sku) {
  skuEditMode.value = true
  editingSkuId.value = sku.id
  Object.assign(skuForm, {
    specs: sku.specs || '',
    price: sku.price,
    stock: sku.stock ?? 1,
    image: sku.image || ''
  })
  skuDialogVisible.value = true
}

async function submitSku() {
  const valid = await skuFormRef.value.validate().catch(() => false)
  if (!valid) return
  skuSaving.value = true
  try {
    if (skuEditMode.value) {
      await updateSku(editingSkuId.value, {
        specs: skuForm.specs.trim(),
        price: Number(skuForm.price),
        image: skuForm.image.trim() || undefined
      })
      ElMessage.success('规格已更新')
    } else {
      await createSku(detail.value.id, {
        specs: skuForm.specs.trim(),
        price: Number(skuForm.price),
        stock: Number(skuForm.stock),
        image: skuForm.image.trim() || undefined
      })
      ElMessage.success('规格已添加')
    }
    skuDialogVisible.value = false
    await refreshDetail()
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    skuSaving.value = false
  }
}

async function handleDeleteSku(sku) {
  try {
    await ElMessageBox.confirm(
      `确定删除规格「${formatSpecs(sku.specs)}」吗？`,
      '提示',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    await deleteSku(sku.id)
    ElMessage.success('规格已删除')
    await refreshDetail()
    await fetchList()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

onMounted(fetchList)
</script>

<template>
  <div class="merchant-products">
    <div class="page-head">
      <div class="head-left">
        <h1>商品管理</h1>
        <span v-if="total" class="head-count">共 {{ total }} 个商品</span>
      </div>
      <el-button type="primary" @click="openCreateSpu">发布商品</el-button>
    </div>

    <div class="toolbar panel">
      <el-input
        v-model="keyword"
        class="search-input"
        placeholder="搜索商品标题"
        clearable
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-button type="primary" @click="handleSearch">搜索</el-button>
      <div class="tabs">
        <button
          v-for="tab in statusTabs"
          :key="tab.label"
          type="button"
          class="tab"
          :class="{ active: status === tab.value }"
          @click="changeStatus(tab.value)"
        >
          {{ tab.label }}
        </button>
      </div>
    </div>

    <div class="panel table-panel">
      <el-table v-loading="loading" :data="list" style="width: 100%">
        <el-table-column label="商品" min-width="300">
          <template #default="{ row }">
            <div class="product-cell">
              <div class="thumb">
                <img
                  v-if="row.mainImage && !brokenImages.has(row.id)"
                  :src="row.mainImage"
                  :alt="row.title"
                  @error="markBroken(row.id)"
                />
                <span v-else class="thumb-empty">暂无图片</span>
              </div>
              <div class="product-info">
                <span class="product-title">{{ row.title }}</span>
                <span class="product-id">商品编号：{{ row.id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="价格" width="170">
          <template #default="{ row }">
            <span v-if="row.minPrice != null" class="price">
              ¥{{ row.minPrice }}
              <template v-if="row.maxPrice != null && Number(row.maxPrice) > Number(row.minPrice)">
                ~ ¥{{ row.maxPrice }}
              </template>
            </span>
            <span v-else class="muted">暂无报价</span>
          </template>
        </el-table-column>

        <el-table-column prop="sales" label="销量" width="90" />

        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="tag" :class="row.status === 1 ? 'on' : 'off'">
              {{ row.status === 1 ? '在售' : '已下架' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="250" align="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button link type="primary" @click="openEditSpu(row)">编辑</el-button>
            <el-button
              link
              :type="row.status === 1 ? 'danger' : 'success'"
              @click="toggleSpu(row)"
            >
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button link type="danger" @click="handleDeleteSpu(row)">删除</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无商品" :image-size="70" />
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

    <el-drawer v-model="drawerVisible" title="商品详情" size="560px" append-to-body>
      <div v-loading="detailLoading" class="drawer-body">
        <template v-if="detail">
          <div class="detail-head">
            <div class="detail-thumb">
              <img
                v-if="detail.mainImage && !brokenImages.has(`spu-${detail.id}`)"
                :src="detail.mainImage"
                :alt="detail.title"
                @error="markBroken(`spu-${detail.id}`)"
              />
              <span v-else class="thumb-empty">暂无图片</span>
            </div>
            <div class="detail-info">
              <h3>{{ detail.title }}</h3>
              <p v-if="detail.subtitle" class="subtitle">{{ detail.subtitle }}</p>
              <p class="meta">已售 {{ detail.sales ?? 0 }} 件</p>
            </div>
          </div>

          <div class="section-title section-title-row">
            <span>规格列表</span>
            <el-button link type="primary" @click="openCreateSku">+ 新增规格</el-button>
          </div>
          <el-table :data="detail.skus || []" size="small">
            <el-table-column label="规格" min-width="140">
              <template #default="{ row }">{{ formatSpecs(row.specs) }}</template>
            </el-table-column>
            <el-table-column label="价格" width="100">
              <template #default="{ row }">¥{{ row.price }}</template>
            </el-table-column>
            <el-table-column prop="stock" label="库存" width="80" />
            <el-table-column label="状态" width="80">
              <template #default="{ row }">
                <span class="tag" :class="row.status === 1 ? 'on' : 'off'">
                  {{ row.status === 1 ? '可售' : '禁售' }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="230" align="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openStockDialog(row)">调库存</el-button>
                <el-button
                  link
                  :type="row.status === 1 ? 'danger' : 'success'"
                  @click="toggleSku(row)"
                >
                  {{ row.status === 1 ? '禁售' : '开售' }}
                </el-button>
                <el-button link type="primary" @click="openEditSku(row)">编辑</el-button>
                <el-button link type="danger" @click="handleDeleteSku(row)">删除</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无规格" :image-size="60" />
            </template>
          </el-table>

          <template v-if="detail.details">
            <div class="section-title">商品详情</div>
            <div class="details-text">{{ detail.details }}</div>
          </template>
        </template>
      </div>
    </el-drawer>

    <el-dialog v-model="stockDialogVisible" title="调整库存" width="360px" append-to-body>
      <div class="stock-form">
        <span class="stock-label">规格</span>
        <span class="stock-specs">{{ stockSku ? formatSpecs(stockSku.specs) : '-' }}</span>
      </div>
      <div class="stock-form">
        <span class="stock-label">库存</span>
        <el-input-number v-model="stockValue" :min="0" :max="999999" />
      </div>
      <template #footer>
        <el-button @click="stockDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="stockSaving" @click="saveStock">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="spuDialogVisible"
      :title="spuDialogTitle"
      width="680px"
      append-to-body
    >
      <el-form ref="spuFormRef" :model="spuForm" :rules="spuRules" label-width="90px">
        <el-form-item label="商品分类" prop="categoryId">
          <el-cascader
            v-model="spuForm.categoryId"
            :options="categories"
            :props="categoryProps"
            placeholder="请选择二级分类"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="商品标题" prop="title">
          <el-input
            v-model="spuForm.title"
            maxlength="10"
            show-word-limit
            placeholder="最多 10 个字符，不能包含空格"
          />
        </el-form-item>
        <el-form-item label="副标题" prop="subtitle">
          <el-input
            v-model="spuForm.subtitle"
            maxlength="10"
            show-word-limit
            placeholder="选填，最多 10 个字符"
          />
        </el-form-item>
        <el-form-item label="主图">
          <ImageUploader v-model="spuForm.mainImage" scene="product" :limit="1" />
        </el-form-item>
        <el-form-item label="图集">
          <ImageUploader v-model="spuForm.images" scene="product" :limit="5" multiple />
        </el-form-item>
        <el-form-item label="运费" prop="shippingFee">
          <div class="shipping-field">
            <el-switch
              v-model="spuForm.freeShipping"
              :active-value="1"
              :inactive-value="0"
              active-text="包邮"
              inactive-text="不包邮"
            />
            <el-input
              v-if="Number(spuForm.freeShipping) === 0"
              v-model="spuForm.shippingFee"
              placeholder="固定运费"
              style="width: 150px"
            >
              <template #prefix>¥</template>
            </el-input>
          </div>
        </el-form-item>
        <el-form-item label="商品详情">
          <el-input
            v-model="spuForm.details"
            type="textarea"
            :rows="3"
            placeholder="选填"
          />
        </el-form-item>

        <template v-if="!editingSpuId">
          <div class="section-title section-title-row">
            <span>规格列表</span>
            <el-button link type="primary" @click="addSkuRow">+ 添加规格</el-button>
          </div>
          <div v-for="(sku, index) in spuForm.skus" :key="index" class="sku-row">
            <el-input v-model="sku.specs" class="sku-specs" placeholder="规格，如：黑色/64G" />
            <el-input v-model="sku.price" class="sku-price" placeholder="价格" />
            <el-input-number
              v-model="sku.stock"
              class="sku-stock"
              :min="1"
              :max="999999"
              controls-position="right"
            />
            <el-button link type="danger" @click="removeSkuRow(index)">删除</el-button>
          </div>
        </template>
        <el-alert
          v-else
          type="info"
          :closable="false"
          show-icon
          title="编辑商品信息需重新选择一次分类；规格请在商品详情的规格列表中维护"
        />
      </el-form>
      <template #footer>
        <el-button @click="spuDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="spuSaving" @click="submitSpu">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="skuDialogVisible"
      :title="skuEditMode ? '编辑规格' : '新增规格'"
      width="460px"
      append-to-body
    >
      <el-form ref="skuFormRef" :model="skuForm" :rules="skuRules" label-width="80px">
        <el-form-item label="规格" prop="specs">
          <el-input v-model="skuForm.specs" placeholder="如：黑色/64G" />
        </el-form-item>
        <el-form-item label="价格" prop="price">
          <el-input v-model="skuForm.price" placeholder="大于 0，最多两位小数" />
        </el-form-item>
        <el-form-item v-if="!skuEditMode" label="库存" prop="stock">
          <el-input-number
            v-model="skuForm.stock"
            :min="1"
            :max="999999"
            controls-position="right"
          />
        </el-form-item>
        <el-form-item label="图片">
          <ImageUploader v-model="skuForm.image" scene="sku" :limit="1" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="skuDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="skuSaving" @click="submitSku">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.merchant-products {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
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

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 14px 18px;
  margin-bottom: 16px;
}

.search-input {
  width: 240px;
}

.tabs {
  display: flex;
  gap: 4px;
  margin-left: auto;
}

.tab {
  padding: 7px 14px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: #666;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.tab:hover {
  color: var(--color-brand);
  background: var(--color-brand-tint);
}

.tab.active {
  color: var(--color-brand);
  background: var(--color-brand-tint);
  font-weight: 600;
}

.table-panel {
  padding: 6px 18px 16px;
}

.product-cell {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 4px 0;
}

.thumb,
.detail-thumb {
  width: 52px;
  height: 52px;
  flex-shrink: 0;
  border-radius: 9px;
  overflow: hidden;
  background: #f7f8fa;
  border: 1px solid var(--color-separator);
}

.thumb img,
.detail-thumb img {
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
  font-size: 10px;
  background: linear-gradient(135deg, #fafbfc, var(--color-bg));
}

.product-info {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 0;
}

.product-title {
  font-size: 14px;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-id {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.price {
  color: var(--color-brand);
  font-size: 14px;
  font-weight: 600;
}

.muted {
  color: var(--color-label-secondary);
  font-size: 13px;
}

.tag {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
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

.drawer-body {
  min-height: 200px;
  padding: 0 4px;
}

.detail-head {
  display: flex;
  gap: 14px;
  padding-bottom: 18px;
  border-bottom: 1px dashed var(--color-separator);
  margin-bottom: 18px;
}

.detail-thumb {
  width: 88px;
  height: 88px;
  border-radius: 12px;
}

.detail-info h3 {
  margin: 0;
  font-size: 17px;
  color: #222;
}

.subtitle {
  margin: 7px 0 0;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.meta {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--color-label-secondary);
}

.section-title {
  margin: 18px 0 10px;
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.shipping-field {
  display: flex;
  align-items: center;
  gap: 14px;
}

.section-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.sku-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.sku-specs {
  flex: 1;
}

.sku-price {
  width: 110px;
  flex-shrink: 0;
}

.sku-stock {
  width: 110px;
  flex-shrink: 0;
}

.details-text {
  white-space: pre-wrap;
  word-break: break-word;
  color: #606266;
  font-size: 13px;
  line-height: 1.8;
}

.stock-form {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}

.stock-label {
  width: 44px;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.stock-specs {
  font-size: 13px;
  color: #333;
}

.table-panel :deep(.el-table th.el-table__cell) {
  background: #fafbfc;
  color: #777;
  font-weight: 500;
}

@media (max-width: 700px) {
  .search-input {
    width: 100%;
  }

  .tabs {
    margin-left: 0;
  }
}
</style>
