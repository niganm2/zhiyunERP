<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item>
        <el-button type="success" icon="Plus" @click="openCreate()">新增根分类</el-button>
        <el-button icon="Refresh" @click="loadTree">刷新</el-button>
      </el-form-item>
    </el-form>

    <el-table
      v-loading="loading"
      :data="treeData"
      row-key="id"
      border
      default-expand-all
      :tree-props="{ children: 'children' }"
    >
      <el-table-column prop="categoryCode" label="分类编码" width="180" />
      <el-table-column prop="categoryName" label="分类名称" min-width="220" />
      <el-table-column prop="sort" label="排序" width="90" align="center" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openCreate(row)">新增下级</el-button>
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="onToggleStatus(row)">
            {{ row.status === 1 ? '停用' : '启用' }}
          </el-button>
          <el-button link type="danger" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="tip">删除前需先清空下级分类，且分类被物料引用时不允许删除（可改为停用）。</div>

    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑分类' : '新增分类'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="上级分类">
          <el-tree-select
            v-model="form.parentId"
            :data="treeData"
            :props="{ label: 'categoryName', value: 'id', children: 'children' }"
            check-strictly
            clearable
            placeholder="不选则为根分类"
            node-key="id"
            :teleported="false"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="分类编码" prop="categoryCode">
          <el-input v-model="form.categoryCode" maxlength="64" placeholder="如 RAW / SEMI / FIN" />
        </el-form-item>
        <el-form-item label="分类名称" prop="categoryName">
          <el-input v-model="form.categoryName" maxlength="128" placeholder="如 原材料" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :controls="false" style="width: 140px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  changeCategoryStatus,
  createCategory,
  deleteCategory,
  getCategoryManageTree,
  updateCategory,
  type CategoryNode,
  type CategorySavePayload
} from '@/api/platform'

const treeData = ref<CategoryNode[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  id: undefined as string | undefined,
  parentId: '' as string,
  categoryCode: '',
  categoryName: '',
  sort: 0,
  status: 1
})

const rules: FormRules = {
  categoryCode: [{ required: true, message: '请输入分类编码', trigger: 'blur' }],
  categoryName: [{ required: true, message: '请输入分类名称', trigger: 'blur' }]
}

/**
 * 去掉空的 children 属性。
 * Element Plus 树形表格对空数组也会渲染展开箭头，点开却是空行，体验很差。
 */
function normalize(nodes: CategoryNode[]): CategoryNode[] {
  return nodes.map((node) => {
    const children = normalize(node.children || [])
    const copy: CategoryNode = { ...node }
    if (children.length > 0) {
      copy.children = children
    } else {
      delete copy.children
    }
    return copy
  })
}

async function loadTree() {
  loading.value = true
  try {
    treeData.value = normalize(await getCategoryManageTree())
  } finally {
    loading.value = false
  }
}

function resetForm() {
  form.id = undefined
  form.parentId = ''
  form.categoryCode = ''
  form.categoryName = ''
  form.sort = 0
  form.status = 1
  formRef.value?.clearValidate()
}

function openCreate(parent?: CategoryNode) {
  resetForm()
  form.parentId = parent ? parent.id : ''
  dialogVisible.value = true
}

function openEdit(row: CategoryNode) {
  resetForm()
  form.id = row.id
  form.parentId = row.parentId && row.parentId !== '0' ? row.parentId : ''
  form.categoryCode = row.categoryCode
  form.categoryName = row.categoryName
  form.sort = row.sort ?? 0
  form.status = row.status
  dialogVisible.value = true
}

async function onSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload: CategorySavePayload = {
        id: form.id,
        parentId: form.parentId || undefined,
        categoryCode: form.categoryCode.trim(),
        categoryName: form.categoryName.trim(),
        sort: form.sort,
        status: form.status
      }
      if (form.id) {
        await updateCategory(payload)
        ElMessage.success('修改成功')
      } else {
        await createCategory(payload)
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadTree()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: CategoryNode) {
  const nextStatus = row.status === 1 ? 0 : 1
  const action = nextStatus === 0 ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(`确定要${action}分类「${row.categoryName}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await changeCategoryStatus(row.id, nextStatus)
  ElMessage.success(`${action}成功`)
  loadTree()
}

async function onDelete(row: CategoryNode) {
  try {
    await ElMessageBox.confirm(`确定要删除分类「${row.categoryName}」吗？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  await deleteCategory(row.id)
  ElMessage.success('删除成功')
  loadTree()
}

onMounted(loadTree)
</script>

<style scoped>
.search {
  margin-bottom: 4px;
}

.tip {
  margin-top: 10px;
  color: rgb(255, 147, 153);
  font-size: 12px;
}
</style>
