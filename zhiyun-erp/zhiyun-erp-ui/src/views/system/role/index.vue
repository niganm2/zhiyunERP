<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item label="角色">
        <el-input
          v-model="query.keyword"
          placeholder="角色标识 / 名称"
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
      <el-button type="primary" icon="Plus" @click="openCreate">新增角色</el-button>
      <span class="total">共 {{ total }} 条</span>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="roleKey" label="角色标识" width="180" />
      <el-table-column prop="roleName" label="角色名" width="160" />
      <el-table-column label="数据范围" width="100" align="center">
        <template #default="{ row }">
          <el-tag>{{ dataScopeMap[row.dataScope] ?? '未知' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="sort" label="排序" width="80" align="center" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-switch
            v-model="row.status"
            :active-value="1"
            :inactive-value="0"
            @change="(val: number) => onToggleStatus(row, val)"
          />
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      background
      layout="total, sizes, prev, pager, next"
      :total="total"
      :page-size="query.pageSize"
      :page-sizes="[10, 20, 50, 100]"
      :current-page="query.pageNo"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑角色' : '新增角色'"
      width="720px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="角色标识" prop="roleKey">
              <el-input v-model="form.roleKey" placeholder="如 PURCHASER" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="角色名" prop="roleName">
              <el-input v-model="form.roleName" placeholder="请输入角色名" maxlength="64" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="数据范围" prop="dataScope">
              <el-select v-model="form.dataScope" style="width: 100%">
                <el-option label="全部数据" :value="1" />
                <el-option label="本部门及以下" :value="2" />
                <el-option label="仅本人" :value="3" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序" prop="sort">
              <el-input-number v-model="form.sort" :min="0" :max="9999" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="请输入备注" maxlength="255" />
        </el-form-item>
        <el-form-item label="菜单分配">
          <el-tree
            ref="treeRef"
            :data="menuTree"
            :props="{ label: 'menuName', children: 'children' }"
            node-key="id"
            show-checkbox
            :default-expand-all="true"
          />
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
import type { ElTree } from 'element-plus'
import {
  changeRoleStatus,
  createRole,
  deleteRole,
  getMenuTree,
  pageRole,
  updateRole,
  type MenuNode,
  type RoleSavePayload,
  type RoleVO
} from '@/api/platform'

const dataScopeMap: Record<number, string> = { 1: '全部', 2: '本部门', 3: '本人' }

const rows = ref<RoleVO[]>([])
const total = ref(0)
const loading = ref(false)
const menuTree = ref<MenuNode[]>([])

const query = reactive({
  keyword: '',
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

/** 弹窗状态 */
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const treeRef = ref<InstanceType<typeof ElTree>>()
const editingId = ref<string | null>(null)

function emptyForm(): RoleSavePayload {
  return {
    roleKey: '',
    roleName: '',
    dataScope: 1,
    sort: 0,
    status: 1,
    remark: ''
  }
}

const form = reactive<RoleSavePayload>(emptyForm())

const rules: FormRules = {
  roleKey: [{ required: true, message: '请输入角色标识', trigger: 'blur' }],
  roleName: [{ required: true, message: '请输入角色名', trigger: 'blur' }],
  dataScope: [{ required: true, message: '请选择数据范围', trigger: 'change' }]
}

async function loadMenuTree() {
  menuTree.value = await getMenuTree()
}

async function loadData() {
  loading.value = true
  try {
    const page = await pageRole({ ...query })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function resetForm() {
  Object.assign(form, emptyForm())
  editingId.value = null
  formRef.value?.clearValidate()
  treeRef.value?.setCheckedKeys([], false)
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: RoleVO) {
  resetForm()
  editingId.value = row.id
  Object.assign(form, {
    id: row.id,
    roleKey: row.roleKey,
    roleName: row.roleName,
    dataScope: row.dataScope,
    sort: row.sort,
    status: row.status,
    remark: row.remark ?? ''
  })
  dialogVisible.value = true
  // 等树渲染完再回显勾选
  setTimeout(() => {
    treeRef.value?.setCheckedKeys(row.menuIds ?? [], false)
  }, 50)
}

async function onSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      // 半选半勾模式：全选 + 半选节点都保存
      const checked = treeRef.value?.getCheckedKeys(false) as string[] | undefined
      const halfChecked = treeRef.value?.getHalfCheckedKeys() as string[] | undefined
      const menuIds = [...(checked ?? []), ...(halfChecked ?? [])]

      const payload: RoleSavePayload = { ...form, menuIds }
      if (editingId.value) {
        payload.id = editingId.value
        await updateRole(payload)
        ElMessage.success('修改成功')
      } else {
        payload.id = undefined
        await createRole(payload)
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadData()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: RoleVO, val: number) {
  const action = val === 0 ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(
      `确定要${action}角色「${row.roleName}」吗？`,
      '提示',
      { type: 'warning' }
    )
  } catch {
    row.status = val === 0 ? 1 : 0
    return
  }
  try {
    await changeRoleStatus(row.id, val)
    ElMessage.success(`${action}成功`)
    loadData()
  } catch {
    row.status = val === 0 ? 1 : 0
  }
}

async function onDelete(row: RoleVO) {
  try {
    await ElMessageBox.confirm(
      `确定要删除角色「${row.roleName}」吗？删除后不可恢复，已分配该角色的用户将失去对应权限。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  await deleteRole(row.id)
  ElMessage.success('删除成功')
  if (rows.value.length === 1 && query.pageNo > 1) {
    query.pageNo -= 1
  }
  loadData()
}

function onSearch() {
  query.pageNo = 1
  loadData()
}

function onReset() {
  query.keyword = ''
  query.status = undefined
  query.pageNo = 1
  loadData()
}

function onPageChange(page: number) {
  query.pageNo = page
  loadData()
}

function onSizeChange(size: number) {
  query.pageSize = size
  query.pageNo = 1
  loadData()
}

onMounted(() => {
  loadMenuTree()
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

.total {
  margin-left: auto;
  color: #909399;
  font-size: 13px;
}

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
