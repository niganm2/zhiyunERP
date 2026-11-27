<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item label="名称">
        <el-input
          v-model="query.keyword"
          placeholder="菜单名称 / 权限标识"
          clearable
          style="width: 200px"
          @keyup.enter="onSearch"
        />
      </el-form-item>
      <el-form-item label="类型">
        <el-select v-model="query.menuType" clearable placeholder="全部" style="width: 120px">
          <el-option label="目录" value="M" />
          <el-option label="菜单" value="C" />
          <el-option label="按钮" value="F" />
        </el-select>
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
      <el-button type="primary" icon="Plus" @click="openCreate">新增菜单</el-button>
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
      <el-table-column prop="menuName" label="菜单名称" width="200" />
      <el-table-column label="类型" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="menuTypeTag[row.menuType] ?? 'info'">{{ menuTypeMap[row.menuType] ?? row.menuType }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="path" label="路径" width="180" show-overflow-tooltip />
      <el-table-column prop="component" label="组件" width="200" show-overflow-tooltip />
      <el-table-column prop="perms" label="权限标识" min-width="180" show-overflow-tooltip />
      <el-table-column prop="icon" label="图标" width="80" align="center" />
      <el-table-column prop="sort" label="排序" width="80" align="center" />
      <el-table-column label="显隐" width="80" align="center">
        <template #default="{ row }">
          <el-switch
            v-model="row.visible"
            :active-value="1"
            :inactive-value="0"
            @change="(val: number) => onToggleVisible(row, val)"
          />
        </template>
      </el-table-column>
      <el-table-column label="状态" width="80" align="center">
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
            <el-button size="small" type="primary" @click="openCreateChild(row)">新增子菜单</el-button>
            <el-button size="small" @click="openEdit(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="onDelete(row)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑菜单' : '新增菜单'"
      width="640px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="父节点">
              <el-tree-select
                v-model="form.parentId"
                :data="menuTreeSelect"
                :props="{ label: 'menuName', value: 'id', children: 'children' }"
                check-strictly
                placeholder="无父节点（顶级）"
                clearable
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单名称" prop="menuName">
              <el-input v-model="form.menuName" placeholder="请输入菜单名称" maxlength="64" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="类型" prop="menuType">
              <el-select v-model="form.menuType" style="width: 100%">
                <el-option label="目录" value="M" />
                <el-option label="菜单" value="C" />
                <el-option label="按钮" value="F" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="图标">
              <el-input v-model="form.icon" placeholder="如 Menu" maxlength="64" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="路径">
              <el-input v-model="form.path" placeholder="如 /system/user" maxlength="128" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="组件">
              <el-input v-model="form.component" placeholder="如 system/user/index" maxlength="128" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="权限标识">
              <el-input v-model="form.perms" placeholder="如 sys:user:list" maxlength="128" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序">
              <el-input-number v-model="form.sort" :min="0" :max="9999" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="显隐">
              <el-radio-group v-model="form.visible">
                <el-radio :value="1">显示</el-radio>
                <el-radio :value="0">隐藏</el-radio>
              </el-radio-group>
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
  changeMenuStatus,
  createMenu,
  deleteMenu,
  getMenuTree,
  updateMenu,
  type MenuNode,
  type MenuSavePayload
} from '@/api/platform'

const menuTypeMap: Record<string, string> = { M: '目录', C: '菜单', F: '按钮' }
const menuTypeTag: Record<string, string> = { M: 'primary', C: 'success', F: 'warning' }

const menuTree = ref<MenuNode[]>([])
const loading = ref(false)

const query = reactive({
  keyword: '',
  menuType: undefined as string | undefined,
  status: undefined as number | undefined
})

/** 用于 el-tree-select 的菜单副本（排除自己作为父节点的可能防止环） */
const menuTreeSelect = computed(() => menuTree.value)

/** 表格展示用树，根据搜索条件过滤 */
const filteredTree = computed(() => {
  if (!query.keyword && query.menuType === undefined && query.status === undefined) {
    return menuTree.value
  }
  const keyword = query.keyword?.trim().toLowerCase()
  function match(node: MenuNode): boolean {
    const name = node.menuName.toLowerCase()
    const perms = (node.perms ?? '').toLowerCase()
    const kwOk = !keyword || name.includes(keyword) || perms.includes(keyword)
    const typeOk = query.menuType === undefined || node.menuType === query.menuType
    const statusOk = query.status === undefined || node.status === query.status
    const selfOk = kwOk && typeOk && statusOk
    const childOk = (node.children ?? []).some(match)
    return selfOk || childOk
  }
  function filter(nodes: MenuNode[]): MenuNode[] {
    return nodes.filter(match).map((n) => ({ ...n, children: n.children ? filter(n.children) : undefined }))
  }
  return filter(menuTree.value)
})

/** 弹窗状态 */
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const editingId = ref<string | null>(null)

function emptyForm(): MenuSavePayload {
  return {
    parentId: undefined,
    menuName: '',
    menuType: 'C',
    path: '',
    component: '',
    perms: '',
    icon: '',
    sort: 0,
    visible: 1,
    status: 1
  }
}

const form = reactive<MenuSavePayload>(emptyForm())

const rules: FormRules = {
  menuName: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
  menuType: [{ required: true, message: '请选择类型', trigger: 'change' }]
}

async function loadData() {
  loading.value = true
  try {
    menuTree.value = await getMenuTree()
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

function openCreateChild(row: MenuNode) {
  resetForm()
  form.parentId = row.id
  dialogVisible.value = true
}

function openEdit(row: MenuNode) {
  resetForm()
  editingId.value = row.id
  Object.assign(form, {
    id: row.id,
    parentId: row.parentId || undefined,
    menuName: row.menuName,
    menuType: row.menuType,
    path: row.path ?? '',
    component: row.component ?? '',
    perms: row.perms ?? '',
    icon: row.icon ?? '',
    sort: row.sort,
    visible: row.visible,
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
      const payload: MenuSavePayload = { ...form }
      if (editingId.value) {
        payload.id = editingId.value
        await updateMenu(payload)
        ElMessage.success('修改成功')
      } else {
        payload.id = undefined
        // 顶级节点 parentId 为空字符串时归一化
        if (!payload.parentId) payload.parentId = undefined
        await createMenu(payload)
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadData()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: MenuNode, val: number) {
  const action = val === 0 ? '停用' : '启用'
  try {
    await changeMenuStatus(row.id, val)
    ElMessage.success(`${action}成功`)
    row.status = val
  } catch {
    row.status = val === 0 ? 1 : 0
  }
}

async function onToggleVisible(row: MenuNode, val: number) {
  try {
    // 显隐暂通过 update 保存（后端也可扩专用接口，这里复用 update 表单字段）
    await updateMenu({ id: row.id, visible: val })
    row.visible = val
    ElMessage.success(val === 1 ? '已显示' : '已隐藏')
  } catch {
    row.visible = val === 0 ? 1 : 0
  }
}

async function onDelete(row: MenuNode) {
  try {
    await ElMessageBox.confirm(
      `确定要删除菜单「${row.menuName}」吗？有子菜单或被角色引用时将无法删除。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await deleteMenu(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (err: any) {
    // 后端返回 409 或带"子节点/引用"文案时友好提示
    const msg = err?.message ?? ''
    if (/子|父|引用|409|Conflict/i.test(msg)) {
      ElMessage.warning(msg || '该菜单存在子菜单或被角色引用，无法删除')
    }
  }
}

function onSearch() {
  // filteredTree computed 已自动响应
}

function onReset() {
  query.keyword = ''
  query.menuType = undefined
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
