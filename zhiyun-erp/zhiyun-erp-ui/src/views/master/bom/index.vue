<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item label="关键字">
        <el-input
          v-model="query.keyword"
          placeholder="BOM 编码 / 产出物料"
          clearable
          style="width: 220px"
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
        <el-button type="success" icon="Plus" @click="openCreate">新增 BOM</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="bomCode" label="BOM 编码" width="160" />
      <el-table-column label="产出物料" min-width="200">
        <template #default="{ row }">
          <span class="code">{{ row.materialCode }}</span>
          <span class="name">{{ row.materialName }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="unitName" label="单位" width="80" align="center" />
      <el-table-column prop="bomVersion" label="版本" width="80" align="center" />
      <el-table-column prop="effectiveDate" label="生效日期" width="120" align="center" />
      <el-table-column prop="lineCount" label="子件数" width="90" align="center" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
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
      :page-sizes="[10, 20, 50]"
      :current-page="query.pageNo"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />

    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑 BOM' : '新增 BOM'"
      width="880px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="BOM 编码" prop="bomCode">
              <el-input v-model="form.bomCode" placeholder="如 BOM-FG-001" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="产出物料" prop="materialId">
              <el-select v-model="form.materialId" filterable placeholder="请选择产出物料" :teleported="false" style="width: 100%">
                <el-option
                  v-for="m in materialOptions"
                  :key="m.id"
                  :label="`${m.materialCode} ${m.materialName}`"
                  :value="m.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="版本">
              <el-input v-model="form.bomVersion" placeholder="V1" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="生效日期" prop="effectiveDate">
              <el-date-picker
                v-model="form.effectiveDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">启用</el-radio>
                <el-radio :value="0">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="255" placeholder="可选" />
        </el-form-item>
      </el-form>

      <div class="lines-head">
        <span class="lines-title">子件明细</span>
        <el-button type="primary" icon="Plus" size="small" @click="addLine">添加明细行</el-button>
      </div>
      <el-table :data="form.lines" border size="small" class="lines-table">
        <el-table-column label="#" type="index" width="50" align="center" />
        <el-table-column label="子件物料" min-width="240">
          <template #default="{ row }">
            <el-select
              v-model="row.materialId"
              filterable
              placeholder="选择子件"
              :teleported="false"
              style="width: 100%"
            >
              <el-option
                v-for="m in childOptions"
                :key="m.id"
                :label="`${m.materialCode} ${m.materialName}`"
                :value="m.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="单位用量" width="140">
          <template #default="{ row }">
            <el-input-number v-model="row.qtyPer" :min="0.0001" :precision="4" :controls="false" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="损耗率" width="130">
          <template #default="{ row }">
            <el-input-number v-model="row.lossRate" :min="0" :max="1" :step="0.01" :precision="4" :controls="false" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="行备注" min-width="160">
          <template #default="{ row }">
            <el-input v-model="row.remark" maxlength="255" placeholder="可选" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeLine($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="lines-tip">损耗率 0~1，如 0.05 表示 5%；子件不能与产出物料相同，且同一 BOM 内不可重复。</div>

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
  changeBomStatus,
  createBom,
  deleteBom,
  getBomDetail,
  listMaterialOptions,
  pageBom,
  updateBom,
  type BomSavePayload,
  type BomVO,
  type MaterialOptionVO
} from '@/api/platform'

interface LineRow {
  materialId: string
  qtyPer: number
  lossRate: number
  remark: string
}

const rows = ref<BomVO[]>([])
const materialOptions = ref<MaterialOptionVO[]>([])
const total = ref(0)
const loading = ref(false)

const query = reactive({
  keyword: '',
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  id: undefined as string | undefined,
  bomCode: '',
  materialId: '',
  bomVersion: 'V1',
  effectiveDate: '',
  status: 1,
  remark: '',
  lines: [] as LineRow[]
})

const rules: FormRules = {
  bomCode: [{ required: true, message: '请输入 BOM 编码', trigger: 'blur' }],
  materialId: [{ required: true, message: '请选择产出物料', trigger: 'change' }],
  effectiveDate: [{ required: true, message: '请选择生效日期', trigger: 'change' }]
}

/** 子件下拉排除当前选中的产出物料，避免自引用 */
const childOptions = computed(() => materialOptions.value.filter((m) => m.id !== form.materialId))

async function loadData() {
  loading.value = true
  try {
    const page = await pageBom({ ...query })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  materialOptions.value = await listMaterialOptions()
}

function resetForm() {
  form.id = undefined
  form.bomCode = ''
  form.materialId = ''
  form.bomVersion = 'V1'
  form.effectiveDate = ''
  form.status = 1
  form.remark = ''
  form.lines = []
  formRef.value?.clearValidate()
}

function addLine() {
  form.lines.push({ materialId: '', qtyPer: 1, lossRate: 0, remark: '' })
}

function removeLine(index: number) {
  form.lines.splice(index, 1)
}

function openCreate() {
  resetForm()
  addLine()
  dialogVisible.value = true
}

async function openEdit(row: BomVO) {
  resetForm()
  // 列表接口不带明细，编辑前必须调详情
  const detail = await getBomDetail(row.id)
  form.id = detail.id
  form.bomCode = detail.bomCode
  form.materialId = detail.materialId
  form.bomVersion = detail.bomVersion || 'V1'
  form.effectiveDate = detail.effectiveDate
  form.status = detail.status
  form.remark = detail.remark || ''
  form.lines = (detail.lines || []).map((l) => ({
    materialId: l.materialId,
    qtyPer: Number(l.qtyPer),
    lossRate: Number(l.lossRate ?? 0),
    remark: l.remark || ''
  }))
  if (form.lines.length === 0) addLine()
  dialogVisible.value = true
}

/** 明细前端校验：至少一行、每行选子件、子件不重复、子件不等于父件 */
function validateLines(): string | null {
  if (form.lines.length === 0) return '至少需要一行子件明细'
  const seen = new Set<string>()
  for (let i = 0; i < form.lines.length; i++) {
    const line = form.lines[i]
    if (!line.materialId) return `第 ${i + 1} 行未选择子件物料`
    if (line.materialId === form.materialId) return `第 ${i + 1} 行子件不能与产出物料相同`
    if (seen.has(line.materialId)) return `子件物料重复：第 ${i + 1} 行`
    seen.add(line.materialId)
    if (!line.qtyPer || line.qtyPer <= 0) return `第 ${i + 1} 行单位用量必须大于 0`
  }
  return null
}

async function onSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    const lineError = validateLines()
    if (lineError) {
      ElMessage.error(lineError)
      return
    }
    saving.value = true
    try {
      const payload: BomSavePayload = {
        id: form.id,
        bomCode: form.bomCode.trim(),
        materialId: form.materialId,
        bomVersion: form.bomVersion?.trim() || 'V1',
        effectiveDate: form.effectiveDate,
        status: form.status,
        remark: form.remark,
        lines: form.lines.map((line, index) => ({
          materialId: line.materialId,
          qtyPer: line.qtyPer,
          lossRate: line.lossRate,
          lineNo: index + 1,
          remark: line.remark
        }))
      }
      if (form.id) {
        await updateBom(payload)
        ElMessage.success('修改成功')
      } else {
        await createBom(payload)
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadData()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: BomVO) {
  const nextStatus = row.status === 1 ? 0 : 1
  const action = nextStatus === 0 ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(`确定要${action} BOM「${row.bomCode}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await changeBomStatus(row.id, nextStatus)
  ElMessage.success(`${action}成功`)
  loadData()
}

async function onDelete(row: BomVO) {
  try {
    await ElMessageBox.confirm(`确定要删除 BOM「${row.bomCode}」吗？删除后不可恢复。`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  await deleteBom(row.id)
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

.code {
  margin-right: 8px;
  color: #909399;
}

.name {
  font-weight: 500;
}

.lines-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 8px 0;
}

.lines-title {
  font-weight: 600;
}

.lines-table {
  margin-bottom: 6px;
}

.lines-tip {
  color: #909399;
  font-size: 12px;
}
</style>
