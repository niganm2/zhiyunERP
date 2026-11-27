<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item label="登录名">
        <el-input
          v-model="query.keyword"
          placeholder="登录名 / 昵称"
          clearable
          style="width: 200px"
          @keyup.enter="onSearch"
        />
      </el-form-item>
      <el-form-item label="部门">
        <el-tree-select
          v-model="query.deptId"
          :data="deptTree"
          :props="{ label: 'deptName', value: 'id', children: 'children' }"
          clearable
          check-strictly
          placeholder="全部部门"
          style="width: 200px"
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
      <el-button type="primary" icon="Plus" @click="openCreate">新增用户</el-button>
      <span class="total">共 {{ total }} 条</span>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="username" label="登录名" width="140" />
      <el-table-column prop="nickname" label="昵称" width="120" />
      <el-table-column prop="deptName" label="部门" width="140" />
      <el-table-column prop="phone" label="电话" width="130" />
      <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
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
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="warning" @click="openResetPwd(row)">重置密码</el-button>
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

    <!-- 新增 / 编辑对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑用户' : '新增用户'"
      width="620px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="登录名" prop="username">
              <el-input
                v-model="form.username"
                :disabled="!!editingId"
                placeholder="请输入登录名"
                maxlength="64"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="form.nickname" placeholder="请输入昵称" maxlength="64" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16" v-if="!editingId">
          <el-col :span="12">
            <el-form-item label="密码" prop="password">
              <el-input v-model="form.password" type="password" show-password placeholder="初始密码" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="部门">
              <el-tree-select
                v-model="form.deptId"
                :data="deptTree"
                :props="{ label: 'deptName', value: 'id', children: 'children' }"
                clearable
                check-strictly
                placeholder="请选择部门"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16" v-else>
          <el-col :span="12">
            <el-form-item label="部门">
              <el-tree-select
                v-model="form.deptId"
                :data="deptTree"
                :props="{ label: 'deptName', value: 'id', children: 'children' }"
                clearable
                check-strictly
                placeholder="请选择部门"
                style="width: 100%"
              />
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
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="电话">
              <el-input v-model="form.phone" placeholder="请输入电话" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱">
              <el-input v-model="form.email" placeholder="请输入邮箱" maxlength="128" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="请输入备注" maxlength="255" />
        </el-form-item>
        <el-form-item label="角色">
          <el-checkbox-group v-model="form.roleIds">
            <el-checkbox v-for="r in roleOptions" :key="r.id" :value="r.id">
              {{ r.roleName }}
            </el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 重置密码对话框 -->
    <el-dialog
      v-model="resetVisible"
      title="重置密码"
      width="440px"
      :close-on-click-modal="false"
    >
      <el-form ref="resetRef" :model="resetPwdForm" :rules="resetRules" label-width="100px">
        <el-form-item label="登录名">
          <el-input :model-value="resetTarget?.username" disabled />
        </el-form-item>
        <el-form-item label="新密码" prop="password">
          <el-input v-model="resetPwdForm.password" type="password" show-password placeholder="请输入新密码" maxlength="32" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetting" @click="onResetSubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  changeUserStatus,
  createUser,
  deleteUser,
  listRoleOptions,
  pageUser,
  resetUserPassword,
  updateUser,
  getDeptTree,
  type DeptNode,
  type RoleOptionVO,
  type UserSavePayload,
  type UserVO
} from '@/api/platform'

const rows = ref<UserVO[]>([])
const total = ref(0)
const loading = ref(false)
const deptTree = ref<DeptNode[]>([])
const roleOptions = ref<RoleOptionVO[]>([])

const query = reactive({
  keyword: '',
  deptId: undefined as string | undefined,
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

/** 弹窗状态 */
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const editingId = ref<string | null>(null)

function emptyForm(): UserSavePayload {
  return {
    username: '',
    nickname: '',
    password: '',
    deptId: undefined,
    phone: '',
    email: '',
    status: 1,
    remark: '',
    roleIds: []
  }
}

const form = reactive<UserSavePayload>(emptyForm())

const rules: FormRules = {
  username: [{ required: true, message: '请输入登录名', trigger: 'blur' }],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 6, message: '密码至少 6 位', trigger: 'blur' }
  ]
}

/** 重置密码 */
const resetVisible = ref(false)
const resetTarget = ref<UserVO | null>(null)
const resetting = ref(false)
const resetRef = ref<FormInstance>()
const resetPwdForm = reactive({ password: '' })
const resetRules: FormRules = {
  password: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码至少 6 位', trigger: 'blur' }
  ]
}

async function loadDeptAndRoles() {
  const [depts, roles] = await Promise.all([getDeptTree(), listRoleOptions()])
  deptTree.value = depts
  roleOptions.value = roles
}

async function loadData() {
  loading.value = true
  try {
    const page = await pageUser({ ...query })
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
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: UserVO) {
  resetForm()
  editingId.value = row.id
  const roleIds = (row.roles ?? []).map((r) => r.id)
  Object.assign(form, {
    id: row.id,
    username: row.username,
    nickname: row.nickname,
    deptId: row.deptId,
    phone: row.phone ?? '',
    email: row.email ?? '',
    status: row.status,
    remark: row.remark ?? '',
    roleIds
  })
  dialogVisible.value = true
}

async function onSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (editingId.value) {
        const payload: UserSavePayload = {
          ...form,
          id: editingId.value,
          // 修改时不传 password，后端保留原密码
          password: undefined,
          username: undefined
        }
        await updateUser(payload)
        ElMessage.success('修改成功')
      } else {
        await createUser({ ...form })
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadData()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: UserVO, val: number) {
  const action = val === 0 ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(
      `确定要${action}用户「${row.username}」吗？`,
      '提示',
      { type: 'warning' }
    )
  } catch {
    row.status = val === 0 ? 1 : 0
    return
  }
  try {
    await changeUserStatus(row.id, val)
    ElMessage.success(`${action}成功`)
    loadData()
  } catch {
    row.status = val === 0 ? 1 : 0
  }
}

async function onDelete(row: UserVO) {
  try {
    await ElMessageBox.confirm(
      `确定要删除用户「${row.username}」吗？删除后不可恢复。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  await deleteUser(row.id)
  ElMessage.success('删除成功')
  if (rows.value.length === 1 && query.pageNo > 1) {
    query.pageNo -= 1
  }
  loadData()
}

function openResetPwd(row: UserVO) {
  resetTarget.value = row
  resetPwdForm.password = ''
  resetVisible.value = true
}

async function onResetSubmit() {
  if (!resetRef.value || !resetTarget.value) return
  await resetRef.value.validate(async (valid) => {
    if (!valid) return
    resetting.value = true
    try {
      await resetUserPassword(resetTarget.value!.id, resetPwdForm.password)
      ElMessage.success('密码重置成功')
      resetVisible.value = false
    } finally {
      resetting.value = false
    }
  })
}

function onSearch() {
  query.pageNo = 1
  loadData()
}

function onReset() {
  query.keyword = ''
  query.deptId = undefined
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
  loadDeptAndRoles()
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
