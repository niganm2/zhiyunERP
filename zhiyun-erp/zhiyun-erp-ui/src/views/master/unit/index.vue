<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item label="关键字">
        <el-input
          v-model="query.keyword"
          placeholder="单位编码 / 名称"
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
        <el-button type="success" icon="Plus" @click="openCreate">新增单位</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="unitCode" label="单位编码" width="160" />
      <el-table-column prop="unitName" label="单位名称" min-width="200" />
      <el-table-column label="数量小数位" width="120" align="center">
        <template #default="{ row }">{{ row.qtyScale }} 位</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="170" fixed="right">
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
      :page-sizes="[10, 20, 50]"
      :current-page="query.pageNo"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />

    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑单位' : '新增单位'"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="106px">
        <el-form-item label="单位编码" prop="unitCode">
          <el-input v-model="form.unitCode" maxlength="32" placeholder="如 PCS / KG" />
        </el-form-item>
        <el-form-item label="单位名称" prop="unitName">
          <el-input v-model="form.unitName" maxlength="64" placeholder="如 个 / 千克" />
        </el-form-item>
        <el-form-item label="数量小数位" prop="qtyScale">
          <el-input-number v-model="form.qtyScale" :min="0" :max="6" style="width: 160px" />
          <span class="hint">0 表示不允许小数</span>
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
  changeUnitStatus,
  createUnit,
  deleteUnit,
  pageUnit,
  updateUnit,
  type UnitSavePayload,
  type UnitVO
} from '@/api/platform'

const rows = ref<UnitVO[]>([])
const total = ref(0)
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()

const query = reactive({
  keyword: '',
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

const form = reactive({
  id: undefined as string | undefined,
  unitCode: '',
  unitName: '',
  qtyScale: 0,
  status: 1
})

const rules: FormRules = {
  unitCode: [{ required: true, message: '请输入单位编码', trigger: 'blur' }],
  unitName: [{ required: true, message: '请输入单位名称', trigger: 'blur' }],
  qtyScale: [{ required: true, message: '请输入数量小数位', trigger: 'blur' }]
}

async function loadData() {
  loading.value = true
  try {
    const page = await pageUnit({ ...query })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function resetForm() {
  form.id = undefined
  form.unitCode = ''
  form.unitName = ''
  form.qtyScale = 0
  form.status = 1
  formRef.value?.clearValidate()
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: UnitVO) {
  resetForm()
  form.id = row.id
  form.unitCode = row.unitCode
  form.unitName = row.unitName
  form.qtyScale = row.qtyScale
  form.status = row.status
  dialogVisible.value = true
}

async function onSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload: UnitSavePayload = {
        id: form.id,
        unitCode: form.unitCode.trim(),
        unitName: form.unitName.trim(),
        qtyScale: form.qtyScale,
        status: form.status
      }
      if (form.id) {
        await updateUnit(payload)
        ElMessage.success('修改成功')
      } else {
        await createUnit(payload)
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadData()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: UnitVO) {
  const nextStatus = row.status === 1 ? 0 : 1
  const action = nextStatus === 0 ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(`确定要${action}单位「${row.unitName}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await changeUnitStatus(row.id, nextStatus)
  ElMessage.success(`${action}成功`)
  loadData()
}

async function onDelete(row: UnitVO) {
  try {
    await ElMessageBox.confirm(`确定要删除单位「${row.unitName}」吗？被物料引用时无法删除。`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  await deleteUnit(row.id)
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

onMounted(loadData)
</script>

<style scoped>
.search {
  margin-bottom: 4px;
}

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}

.hint {
  margin-left: 10px;
  color: #909399;
  font-size: 12px;
}
</style>
