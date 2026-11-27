<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item label="名称">
        <el-input
          v-model="query.keyword"
          placeholder="部门名称 / 负责人"
          clearable
          style="width: 200px"
          @keyup.enter="onSearch"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="onSearch">查询</el-button>
        <el-button icon="Refresh" @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <el-button type="primary" icon="Plus" @click="openCreate">新增部门</el-button>
    </div>

    <el-table
      v-loading="loading"
      :data="filteredTree"
      border
      stripe
      row-key="id"
      :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
      default-expand-all
    >
      <el-table-column prop="deptName" label="部门名称" min-width="220" />
      <el-table-column prop="leader" label="负责人" min-width="120" />
      <el-table-column prop="phone" label="联系电话" min-width="150" />
      <el-table-column prop="sort" label="排序" min-width="80" align="center" />
      <el-table-column label="状态" min-width="100" align="center">
        <template #default="{ row }">
          <el-switch
            v-model="row.status"
            :active-value="1"
            :inactive-value="0"
            @change="(val: number) => onToggleStatus(row, val)"
          />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <div class="row-actions">
            <el-button size="small" type="primary" @click="openCreateChild(row)">新增子部门</el-button>
            <el-button size="small" @click="openEdit(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="onDelete(row)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑部门' : '新增部门'"
      width="560px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="父部门">
          <el-tree-select
            v-model="form.parentId"
            :data="deptTree"
            :props="{ label: 'deptName', value: 'id', children: 'children' }"
            check-strictly
            placeholder="无父部门（顶级）"
            clearable
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="部门名称" prop="deptName">
          <el-input v-model="form.deptName" placeholder="请输入部门名称" maxlength="64" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="负责人">
              <el-input v-model="form.leader" placeholder="请输入负责人" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话">
              <el-input v-model="form.phone" placeholder="请输入电话" maxlength="32" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="排序">
              <el-input-number v-model="form.sort" :min="0" :max="9999" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">启用</el-radio>
                <el-radio :value="0">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  changeDeptStatus,
  createDept,
  deleteDept,
  getDeptTree,
  updateDept,
  type DeptNode,
  type DeptSavePayload
} from '@/api/platform'

const deptTree = ref<DeptNode[]>([])
const loading = ref(false)

const query = reactive({
  keyword: '',
  status: undefined as number | undefined
})

/** 表格展示用树，根据搜索条件过滤 */
const filteredTree = computed(() => {
  if (!query.keyword && query.status === undefined) return deptTree.value
  const keyword = query.keyword?.trim().toLowerCase()
  function match(node: DeptNode): boolean {
    const name = node.deptName.toLowerCase()
    const leader = (node.leader ?? '').toLowerCase()
    const kwOk = !keyword || name.includes(keyword) || leader.includes(keyword)
    const statusOk = query.status === undefined || node.status === query.status
    const selfOk = kwOk && statusOk
    const childOk = (node.children ?? []).some(match)
    return selfOk || childOk
  }
  function filter(nodes: DeptNode[]): DeptNode[] {
    return nodes.filter(match).map((n) => ({ ...n, children: n.children ? filter(n.children) : undefined }))
  }
  return filter(deptTree.value)
})

/** 弹窗状态 */
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const editingId = ref<string | null>(null)

function emptyForm(): DeptSavePayload {
  return {
    parentId: undefined,
    deptName: '',
    leader: '',
    phone: '',
    sort: 0,
    status: 1
  }
}

const form = reactive<DeptSavePayload>(emptyForm())

const rules: FormRules = {
  deptName: [{ required: true, message: '请输入部门名称', trigger: 'blur' }]
}

async function loadData() {
  loading.value = true
  try {
    deptTree.value = await getDeptTree()
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, emptyForm())
  editingId.value = null
  formRef.value?.clearValidate()
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openCreateChild(row: DeptNode) {
  resetForm()
  form.parentId = row.id
  dialogVisible.value = true
}

function openEdit(row: DeptNode) {
  resetForm()
  editingId.value = row.id
  Object.assign(form, {
    id: row.id,
    parentId: row.parentId || undefined,
    deptName: row.deptName,
    leader: row.leader ?? '',
    phone: row.phone ?? '',
    sort: row.sort,
    status: row.status
  })
  dialogVisible.value = true
}

async function onSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload: DeptSavePayload = { ...form }
      if (editingId.value) {
        payload.id = editingId.value
        await updateDept(payload)
        ElMessage.success('修改成功')
      } else {
        payload.id = undefined
        if (!payload.parentId) payload.parentId = undefined
        await createDept(payload)
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadData()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: DeptNode, val: number) {
  const action = val === 0 ? '停用' : '启用'
  try {
    await changeDeptStatus(row.id, val)
    ElMessage.success(`${action}成功`)
    row.status = val
  } catch {
    row.status = val === 0 ? 1 : 0
  }
}

async function onDelete(row: DeptNode) {
  try {
    await ElMessageBox.confirm(
      `确定要删除部门「${row.deptName}」吗？存在子部门或有用户引用时将无法删除。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await deleteDept(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (err: any) {
    const msg = err?.message ?? ''
    if (/子|父|引用|用户|409|Conflict/i.test(msg)) {
      ElMessage.warning(msg || '该部门存在子部门或有用户引用，无法删除')
    }
  }
}

function onSearch() {
  // filteredTree computed 自动响应
}

function onReset() {
  query.keyword = ''
  query.status = undefined
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.search {
  margin-bottom: 4px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

/* 操作列：三个按钮同一行，宽度不够时也不换行 */
.row-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  white-space: nowrap;
}

.row-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>
