<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminCategories,
  createCategory,
  updateCategory,
  deleteCategory
} from '@/api/admin/category'

const loading = ref(false)
const tree = ref([])

const dialogVisible = ref(false)
const dialogTitle = ref('新增分类')
const editingId = ref(null)
const formRef = ref()
const saving = ref(false)
const form = reactive({ parentId: 0, parentName: '一级分类', name: '', sort: null })

const rules = {
  name: [
    { required: true, message: '请输入分类名称', trigger: 'blur' },
    { max: 20, message: '分类名称最多 20 个字符', trigger: 'blur' }
  ]
}

async function fetchTree() {
  loading.value = true
  try {
    tree.value = (await getAdminCategories()) || []
  } catch (e) {
    tree.value = []
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, { parentId: 0, parentName: '一级分类', name: '', sort: null })
  nextTick(() => formRef.value?.clearValidate())
}

function openCreateRoot() {
  editingId.value = null
  dialogTitle.value = '新增一级分类'
  resetForm()
  dialogVisible.value = true
}

function openCreateChild(parent) {
  editingId.value = null
  dialogTitle.value = `新增二级分类 · ${parent.name}`
  resetForm()
  form.parentId = parent.id
  form.parentName = parent.name
  dialogVisible.value = true
}

function openEdit(node) {
  editingId.value = node.id
  dialogTitle.value = '编辑分类'
  resetForm()
  form.name = node.name
  form.sort = node.sort
  dialogVisible.value = true
}

async function submitForm() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (editingId.value) {
      await updateCategory(editingId.value, {
        name: form.name.trim(),
        sort: form.sort === null || form.sort === '' ? undefined : Number(form.sort)
      })
      ElMessage.success('分类已更新')
    } else {
      await createCategory({
        parentId: form.parentId,
        name: form.name.trim(),
        sort: form.sort === null || form.sort === '' ? undefined : Number(form.sort)
      })
      ElMessage.success('分类已创建')
    }
    dialogVisible.value = false
    await fetchTree()
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function handleDelete(node) {
  try {
    await ElMessageBox.confirm(
      `确定删除分类「${node.name}」吗？存在子分类或已挂商品时无法删除。`,
      '提示',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  try {
    await deleteCategory(node.id)
    ElMessage.success('分类已删除')
    await fetchTree()
  } catch (e) {
    // 错误提示由拦截器统一处理
  }
}

onMounted(fetchTree)
</script>

<template>
  <div class="admin-categories">
    <div class="page-head">
      <div class="head-left">
        <h1>分类管理</h1>
        <span class="head-count">一级分类 {{ tree.length }} 个</span>
      </div>
      <el-button type="primary" @click="openCreateRoot">新增一级分类</el-button>
    </div>

    <div v-loading="loading" class="panel tree-panel">
      <div v-if="tree.length" class="cat-groups">
        <div v-for="root in tree" :key="root.id" class="cat-group">
          <div class="group-head">
            <div class="group-title">
              <span class="cat-name">{{ root.name }}</span>
              <span class="cat-meta">编号 {{ root.id }} · 排序 {{ root.sort }} · 商品 {{ root.spuCount }} 件</span>
            </div>
            <div class="group-actions">
              <el-button link type="primary" @click="openCreateChild(root)">新增子分类</el-button>
              <el-button link type="primary" @click="openEdit(root)">编辑</el-button>
              <el-button link type="danger" @click="handleDelete(root)">删除</el-button>
            </div>
          </div>

          <div v-if="(root.children || []).length" class="children">
            <div v-for="child in root.children" :key="child.id" class="child-row">
              <div class="child-info">
                <span class="child-name">{{ child.name }}</span>
                <span class="child-meta">
                 编号 {{ child.id }} · 排序 {{ child.sort }} · 商品 {{ child.spuCount }} 件
                </span>
              </div>
              <div class="child-actions">
                <el-button link type="primary" @click="openEdit(child)">编辑</el-button>
                <el-button link type="danger" @click="handleDelete(child)">删除</el-button>
              </div>
            </div>
          </div>
          <div v-else class="children-empty">暂无二级分类</div>
        </div>
      </div>
      <el-empty v-else description="暂无分类" :image-size="70" />
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="440px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item v-if="!editingId" label="上级分类">
          <el-input :model-value="form.parentName" disabled />
        </el-form-item>
        <el-form-item label="分类名称" prop="name">
          <el-input v-model="form.name" maxlength="20" placeholder="请输入分类名称" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number
            v-model="form.sort"
            :min="1"
            :max="9999"
            controls-position="right"
            placeholder="不填则自动排序"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.admin-categories {
  width: 100%;
}

.page-head {
  display: flex;
  align-items: center;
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

.panel {
  background: #fff;
  border-radius: 14px;
  border: 1px solid var(--color-separator);
  box-shadow: 0 4px 16px rgba(17, 24, 39, 0.04);
}

.tree-panel {
  padding: 8px 20px 20px;
  min-height: 200px;
}

.cat-groups {
  display: flex;
  flex-direction: column;
}

.cat-group + .cat-group {
  border-top: 1px solid var(--color-bg);
}

.group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 0;
}

.group-title {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
  min-width: 0;
}

.cat-name {
  font-size: 15px;
  font-weight: 600;
  color: #333;
}

.cat-meta {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.group-actions {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 6px;
}

.children {
  padding: 4px 0 14px 18px;
  border-left: 2px solid var(--color-info-tint);
  margin-left: 4px;
}

.child-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 10px 12px;
  border-radius: 8px;
  transition: background 0.2s;
}

.child-row:hover {
  background: var(--color-bg);
}

.child-info {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
}

.child-name {
  font-size: 14px;
  color: #444;
}

.child-meta {
  font-size: 12px;
  color: var(--color-label-secondary);
}

.child-actions {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 4px;
}

.children-empty {
  padding: 10px 0 16px 20px;
  font-size: 12px;
  color: var(--color-label-tertiary);
}
</style>
