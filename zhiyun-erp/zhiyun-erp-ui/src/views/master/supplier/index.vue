<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item label="关键字">
        <el-input
          v-model="query.keyword"
          placeholder="供应商编码 / 名称"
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
        <el-button type="success" icon="Plus" @click="openCreate">新增供应商</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="supplierCode" label="供应商编码" width="140" />
      <el-table-column prop="supplierName" label="供应商名称" min-width="200" />
      <el-table-column prop="contact" label="联系人" width="110" />
      <el-table-column prop="phone" label="联系电话" width="140" />
      <el-table-column prop="paymentTerm" label="账期(天)" width="100" align="right" />
      <el-table-column prop="taxNo" label="税号" width="180" show-overflow-tooltip />
      <el-table-column prop="address" label="地址" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="onToggleStatus(row)">
            {{ row.status === 1 ? '停用' : '启用' }}
          </el-button>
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
      :title="editingId ? '编辑供应商' : '新增供应商'"
      width="620px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="供应商编码" prop="supplierCode">
              <el-input v-model="form.supplierCode" placeholder="如 SUP-003" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="供应商名称" prop="supplierName">
              <el-input v-model="form.supplierName" placeholder="请输入供应商名称" maxlength="128" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="联系人">
              <el-input v-model="form.contact" placeholder="请输入联系人" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话">
              <el-input v-model="form.phone" placeholder="请输入联系电话" maxlength="32" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="账期(天)" prop="paymentTerm">
              <el-input-number v-model="form.paymentTerm" :min="0" :max="3650" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="税号">
              <el-input v-model="form.taxNo" placeholder="统一社会信用代码" maxlength="64" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="地址">
          <el-input v-model="form.address" placeholder="请输入地址" maxlength="255" />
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
  changeSupplierStatus,
  createSupplier,
  deleteSupplier,
  pageSupplier,
  updateSupplier,
  type SupplierSavePayload,
  type SupplierVO
} from '@/api/platform'

const rows = ref<SupplierVO[]>([])
const total = ref(0)
const loading = ref(false)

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
/** 非空表示编辑模式 */
const editingId = ref<string | null>(null)

function emptyForm(): SupplierSavePayload {
  return {
    supplierCode: '',
    supplierName: '',
    contact: '',
    phone: '',
    address: '',
    taxNo: '',
    paymentTerm: 30,
    status: 1
  }
}

const form = reactive<SupplierSavePayload>(emptyForm())

const rules: FormRules = {
  supplierCode: [{ required: true, message: '请输入供应商编码', trigger: 'blur' }],
  supplierName: [{ required: true, message: '请输入供应商名称', trigger: 'blur' }],
  paymentTerm: [{ required: true, message: '请输入账期', trigger: 'blur' }]
}

async function loadData() {
  loading.value = true
  try {
    // undefined 的字段不会被 axios 拼进 URL，等价于「不筛选」
    const page = await pageSupplier({ ...query })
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

function openEdit(row: SupplierVO) {
  resetForm()
  editingId.value = row.id
  Object.assign(form, {
    id: row.id,
    supplierCode: row.supplierCode,
    supplierName: row.supplierName,
    contact: row.contact ?? '',
    phone: row.phone ?? '',
    address: row.address ?? '',
    taxNo: row.taxNo ?? '',
    paymentTerm: row.paymentTerm ?? 0,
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
      if (editingId.value) {
        await updateSupplier({ ...form, id: editingId.value })
        ElMessage.success('修改成功')
      } else {
        // 新增时 id 传 undefined，不会被序列化到请求体
        await createSupplier({ ...form, id: undefined })
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadData()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: SupplierVO) {
  const nextStatus = row.status === 1 ? 0 : 1
  const action = nextStatus === 0 ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(
      `确定要${action}供应商「${row.supplierName}」吗？停用后不能被新采购单与价格选用。`,
      '提示',
      { type: 'warning' }
    )
  } catch {
    return
  }
  await changeSupplierStatus(row.id, nextStatus)
  ElMessage.success(`${action}成功`)
  loadData()
}

async function onDelete(row: SupplierVO) {
  try {
    await ElMessageBox.confirm(
      `确定要删除供应商「${row.supplierName}」吗？删除后不可恢复，存在价格记录的供应商只能停用。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  await deleteSupplier(row.id)
  ElMessage.success('删除成功')
  // 删除后当前页可能为空，回退到上一页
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
  loadData()
})
</script>

<style scoped>
.search {
  margin-bottom: 4px;
}

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
