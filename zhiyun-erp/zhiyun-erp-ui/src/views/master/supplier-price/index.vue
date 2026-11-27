<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item label="供应商">
        <el-select v-model="query.supplierId" clearable placeholder="全部供应商" style="width: 220px">
          <el-option
            v-for="s in suppliers"
            :key="s.id"
            :label="`${s.supplierCode} ${s.supplierName}`"
            :value="s.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="物料">
        <el-input
          v-model="query.keyword"
          placeholder="物料编码 / 名称"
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
        <el-button type="success" icon="Plus" @click="openCreate">新增价格</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="supplierCode" label="供应商编码" width="130" />
      <el-table-column prop="supplierName" label="供应商名称" min-width="180" />
      <el-table-column prop="materialCode" label="物料编码" width="130" />
      <el-table-column prop="materialName" label="物料名称" min-width="160" />
      <el-table-column prop="spec" label="规格型号" min-width="150" />
      <el-table-column prop="unitName" label="单位" width="80" align="center" />
      <el-table-column label="未税单价" width="120" align="right">
        <template #default="{ row }">{{ fmtPrice(row.price) }}</template>
      </el-table-column>
      <el-table-column label="税率" width="100" align="right">
        <template #default="{ row }">{{ fmtPercent(row.taxRate) }}</template>
      </el-table-column>
      <el-table-column prop="effectiveDate" label="生效日期" width="120" align="center" />
      <el-table-column label="失效日期" width="120" align="center">
        <template #default="{ row }">{{ row.expireDate || '长期有效' }}</template>
      </el-table-column>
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
      :title="editingId ? '编辑供应商价格' : '新增供应商价格'"
      width="640px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="供应商" prop="supplierId">
              <el-select v-model="form.supplierId" placeholder="请选择供应商" :teleported="false" style="width: 100%">
                <el-option
                  v-for="s in suppliers"
                  :key="s.id"
                  :label="`${s.supplierCode} ${s.supplierName}`"
                  :value="s.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物料" prop="materialId">
              <el-select
                v-model="form.materialId"
                placeholder="请选择物料"
                filterable
                :teleported="false"
                style="width: 100%"
              >
                <el-option
                  v-for="m in materials"
                  :key="m.id"
                  :label="`${m.materialCode} ${m.materialName}`"
                  :value="m.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="未税单价" prop="price">
              <el-input-number v-model="form.price" :min="0" :step="0.01" :precision="4" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="税率" prop="taxRate">
              <el-input-number
                v-model="form.taxRate"
                :min="0"
                :max="1"
                :step="0.01"
                :precision="4"
                style="width: 100%"
              />
              <div class="hint">小数形式，如 0.13 表示 13%</div>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="生效日期" prop="effectiveDate">
              <el-date-picker
                v-model="form.effectiveDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="请选择生效日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="失效日期">
              <el-date-picker
                v-model="form.expireDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="为空表示长期有效"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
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
  changeSupplierPriceStatus,
  createSupplierPrice,
  deleteSupplierPrice,
  listMaterialOptions,
  listSupplierOptions,
  pageSupplierPrice,
  updateSupplierPrice,
  type MaterialOptionVO,
  type SupplierOptionVO,
  type SupplierPriceSavePayload,
  type SupplierPriceVO
} from '@/api/platform'

const rows = ref<SupplierPriceVO[]>([])
const suppliers = ref<SupplierOptionVO[]>([])
const materials = ref<MaterialOptionVO[]>([])
const total = ref(0)
const loading = ref(false)

const query = reactive({
  supplierId: undefined as string | undefined,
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

function emptyForm(): SupplierPriceSavePayload {
  return {
    supplierId: '',
    materialId: '',
    price: 0,
    taxRate: 0.13,
    effectiveDate: '',
    expireDate: null,
    status: 1
  }
}

const form = reactive<SupplierPriceSavePayload>(emptyForm())

const rules: FormRules = {
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  materialId: [{ required: true, message: '请选择物料', trigger: 'change' }],
  price: [{ required: true, message: '请输入未税单价', trigger: 'blur' }],
  taxRate: [{ required: true, message: '请输入税率', trigger: 'blur' }],
  effectiveDate: [{ required: true, message: '请选择生效日期', trigger: 'change' }]
}

/** 单价保留 4 位，与数据库 DECIMAL(18,4) 对齐 */
function fmtPrice(value: number): string {
  return Number(value ?? 0).toFixed(4)
}

/** 税率按百分比展示 */
function fmtPercent(value: number): string {
  return `${(Number(value ?? 0) * 100).toFixed(2)}%`
}

async function loadData() {
  loading.value = true
  try {
    // undefined 的字段不会被 axios 拼进 URL，等价于「不筛选」
    const page = await pageSupplierPrice({ ...query })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  const [supplierList, materialList] = await Promise.all([listSupplierOptions(), listMaterialOptions()])
  suppliers.value = supplierList
  materials.value = materialList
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

function openEdit(row: SupplierPriceVO) {
  resetForm()
  editingId.value = row.id
  Object.assign(form, {
    id: row.id,
    supplierId: row.supplierId,
    materialId: row.materialId,
    price: Number(row.price ?? 0),
    taxRate: Number(row.taxRate ?? 0),
    effectiveDate: row.effectiveDate,
    expireDate: row.expireDate || null,
    status: row.status
  })
  dialogVisible.value = true
}

async function onSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    // 失效日期为空时明确传 null，避免空字符串被后端当成日期解析
    const payload: SupplierPriceSavePayload = { ...form, expireDate: form.expireDate || null }
    saving.value = true
    try {
      if (editingId.value) {
        await updateSupplierPrice({ ...payload, id: editingId.value })
        ElMessage.success('修改成功')
      } else {
        await createSupplierPrice({ ...payload, id: undefined })
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadData()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: SupplierPriceVO) {
  const nextStatus = row.status === 1 ? 0 : 1
  const action = nextStatus === 0 ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(
      `确定要${action}供应商「${row.supplierName}」对物料「${row.materialName}」的这条价格吗？`,
      '提示',
      { type: 'warning' }
    )
  } catch {
    return
  }
  await changeSupplierPriceStatus(row.id, nextStatus)
  ElMessage.success(`${action}成功`)
  loadData()
}

async function onDelete(row: SupplierPriceVO) {
  try {
    await ElMessageBox.confirm(
      `确定要删除供应商「${row.supplierName}」对物料「${row.materialName}」的这条价格吗？删除后不可恢复。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  await deleteSupplierPrice(row.id)
  ElMessage.success('删除成功')
  // 删除后当前页可能为空，回退到第一页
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
  query.supplierId = undefined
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
  loadOptions()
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

.hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.2;
}
</style>
