<template>
  <el-card shadow="never" class="page-card">
    <!-- 筛选区 -->
    <el-form :inline="true" @submit.prevent>
      <el-form-item label="工单号">
        <el-input v-model="query.keyword" placeholder="工单号模糊查询" clearable style="width: 180px" @keyup.enter="load(1)" />
      </el-form-item>
      <el-form-item label="产出物料">
        <el-select v-model="query.materialId" placeholder="全部" clearable filterable style="width: 210px">
          <el-option v-for="m in materialOptions" :key="m.id" :label="`${m.materialCode} ${m.materialName}`" :value="m.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="(v, k) in WORK_ORDER_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
      </el-form-item>
      <el-form-item label="计划开工">
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
          start-placeholder="开始日期" end-placeholder="结束日期" style="width: 250px" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="load(1)">查询</el-button>
        <el-button icon="Refresh" @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 工具栏 -->
    <div class="toolbar">
      <el-button type="primary" icon="Plus" @click="openEdit()">新增工单</el-button>
      <span class="tip">草稿可修改用料；下达后可领料、可完工入库。</span>
    </div>

    <!-- 列表 -->
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="woNo" label="工单号" width="160" fixed />
      <el-table-column label="产出物料" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <span>{{ row.materialCode }} {{ row.materialName }}</span>
          <span class="opt-sub">{{ row.spec }} / {{ row.unitName }}</span>
        </template>
      </el-table-column>
      <el-table-column label="计划数量" width="105" align="right">
        <template #default="{ row }">{{ Number(row.planQty).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="已完工" width="100" align="right">
        <template #default="{ row }">{{ Number(row.finishedQty).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="未完工" width="100" align="right">
        <template #default="{ row }">
          <span :class="{ 'warn-text': Number(row.remainQty) > 0 }">{{ Number(row.remainQty).toFixed(2) }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="planStart" label="计划开工" width="110" align="center" />
      <el-table-column prop="planEnd" label="计划完工" width="110" align="center" />
      <el-table-column prop="lineCount" label="用料行" width="80" align="center" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="WORK_ORDER_STATUS[row.status as keyof typeof WORK_ORDER_STATUS]?.type" disable-transitions>
            {{ WORK_ORDER_STATUS[row.status as keyof typeof WORK_ORDER_STATUS]?.label ?? row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="160" />
      <el-table-column label="操作" width="210" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDetail(row.id)">详情</el-button>
          <template v-if="row.status === 0">
            <el-button link type="primary" size="small" @click="openEdit(row.id)">编辑</el-button>
            <el-button link type="success" size="small" @click="onRelease(row)">下达</el-button>
            <el-button link type="danger" size="small" @click="onDelete(row)">删除</el-button>
          </template>
          <el-button v-if="row.status === 1 || row.status === 2" link type="warning" size="small" @click="onClose(row)">关闭</el-button>
        </template>
      </el-table-column>
      <template #empty>暂无生产工单，点击「新增工单」创建第一张</template>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="total"
      v-model:current-page="query.pageNo" v-model:page-size="query.pageSize"
      :page-sizes="[10, 20, 50]" @current-change="load()" @size-change="load(1)" />

    <!-- 新增 / 编辑弹窗 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑生产工单' : '新增生产工单'" width="1000px" top="6vh" destroy-on-close>
      <el-form label-width="90px">
        <el-row :gutter="16">
          <el-col :span="10">
            <el-form-item label="产出物料" required>
              <el-select v-model="form.materialId" filterable placeholder="选择成品 / 半成品" :teleported="false" style="width: 100%">
                <el-option v-for="m in materialOptions" :key="m.id" :value="m.id" :label="`${m.materialCode} ${m.materialName}`">
                  <span>{{ m.materialCode }} {{ m.materialName }}</span>
                  <span class="opt-sub-inline">{{ m.spec }} / {{ m.unitName }}</span>
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="计划数量" required>
              <el-input-number v-model="form.planQty" :min="0" :precision="4" :controls="false" style="width: 100%" placeholder="> 0" />
            </el-form-item>
          </el-col>
          <el-col :span="4">
            <el-form-item label="计划开工" required>
              <el-date-picker v-model="form.planStart" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="4">
            <el-form-item label="计划完工" required>
              <el-date-picker v-model="form.planEnd" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="255" placeholder="选填，255 字以内" />
        </el-form-item>

        <!-- 用料明细 -->
        <el-form-item label="用料明细" required>
          <div class="lines-wrap">
            <el-table :data="form.lines" border size="small">
              <el-table-column label="用料物料" min-width="260">
                <template #default="{ row }">
                  <el-select v-model="row.materialId" filterable placeholder="选择物料" :teleported="false" style="width: 100%">
                    <el-option v-for="m in materialOptions" :key="m.id" :value="m.id" :label="`${m.materialCode} ${m.materialName}`">
                      <span>{{ m.materialCode }} {{ m.materialName }}</span>
                      <span class="opt-sub-inline">{{ m.spec }} / {{ m.unitName }}</span>
                    </el-option>
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column label="需求数量" width="150">
                <template #default="{ row }">
                  <el-input-number v-model="row.requireQty" :min="0" :precision="4" :controls="false" style="width: 100%" placeholder="> 0" />
                </template>
              </el-table-column>
              <el-table-column prop="unitName" label="单位" width="90" align="center">
                <template #default="{ row }">{{ unitNameOf(row.materialId) }}</template>
              </el-table-column>
              <el-table-column label="" width="60" align="center">
                <template #default="{ $index }">
                  <el-button link type="danger" icon="Delete" @click="form.lines.splice($index, 1)" />
                </template>
              </el-table-column>
            </el-table>
            <div class="lines-footer">
              <el-button icon="Plus" size="small" @click="addLine">添加用料</el-button>
              <span class="totals">合计需求数量：<b>{{ totalRequire.toFixed(2) }}</b></span>
            </div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存（草稿）</el-button>
      </template>
    </el-dialog>

    <!-- 详情弹窗（只读） -->
    <el-dialog v-model="detailVisible" :title="`生产工单详情 ${detail?.woNo ?? ''}`" width="900px" top="6vh">
      <template v-if="detail">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="工单号">{{ detail.woNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="WORK_ORDER_STATUS[detail.status as keyof typeof WORK_ORDER_STATUS]?.type" disable-transitions>
              {{ WORK_ORDER_STATUS[detail.status as keyof typeof WORK_ORDER_STATUS]?.label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ detail.createTime }}</el-descriptions-item>
          <el-descriptions-item label="产出物料">{{ detail.materialCode }} {{ detail.materialName }}</el-descriptions-item>
          <el-descriptions-item label="规格">{{ detail.spec || '—' }}</el-descriptions-item>
          <el-descriptions-item label="单位">{{ detail.unitName }}</el-descriptions-item>
          <el-descriptions-item label="计划数量">{{ Number(detail.planQty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="已完工">{{ Number(detail.finishedQty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="未完工">{{ Number(detail.remainQty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="计划开工">{{ detail.planStart }}</el-descriptions-item>
          <el-descriptions-item label="计划完工">{{ detail.planEnd }}</el-descriptions-item>
          <el-descriptions-item label="实际开工">{{ detail.actualStart || '—' }}</el-descriptions-item>
          <el-descriptions-item label="实际完工">{{ detail.actualEnd || '—' }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="detail.lines ?? []" border size="small" style="margin-top: 12px">
          <el-table-column prop="lineNo" label="#" width="50" align="center" />
          <el-table-column prop="materialCode" label="物料编码" width="110" />
          <el-table-column prop="materialName" label="物料名称" min-width="150" show-overflow-tooltip />
          <el-table-column prop="spec" label="规格" width="110" show-overflow-tooltip />
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
          <el-table-column label="需求数量" width="100" align="right">
            <template #default="{ row }">{{ Number(row.requireQty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="已领用" width="100" align="right">
            <template #default="{ row }">{{ Number(row.issuedQty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="剩余可领" width="100" align="right">
            <template #default="{ row }">{{ Number(row.remainQty).toFixed(2) }}</template>
          </el-table-column>
        </el-table>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listMaterialOptions } from '@/api/platform'
import type { MaterialOptionVO } from '@/api/platform'
import {
  WORK_ORDER_STATUS, pageWorkOrder, getWorkOrderDetail, createWorkOrder,
  updateWorkOrder, releaseWorkOrder, closeWorkOrder, deleteWorkOrder
} from '@/api/production'
import type { WorkOrderVO } from '@/api/production'

/** 可编辑用料行 */
interface EditableLine {
  materialId?: string
  requireQty?: number
}

const loading = ref(false)
const rows = ref<WorkOrderVO[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  keyword: '',
  materialId: undefined as string | undefined,
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

const materialOptions = ref<MaterialOptionVO[]>([])

async function load(pageNo?: number) {
  if (pageNo) query.pageNo = pageNo
  loading.value = true
  try {
    const res = await pageWorkOrder({
      keyword: query.keyword || undefined,
      materialId: query.materialId,
      status: query.status,
      dateFrom: dateRange.value?.[0],
      dateTo: dateRange.value?.[1],
      pageNo: query.pageNo,
      pageSize: query.pageSize
    })
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function onReset() {
  query.keyword = ''
  query.materialId = undefined
  query.status = undefined
  dateRange.value = null
  load(1)
}

function unitNameOf(materialId?: string) {
  if (!materialId) return '—'
  return materialOptions.value.find(m => m.id === materialId)?.unitName ?? '—'
}

// ==================== 新增 / 编辑 ====================

const editVisible = ref(false)
const saving = ref(false)
const form = reactive<{
  id?: string
  materialId?: string
  planQty?: number
  planStart: string
  planEnd: string
  remark: string
  lines: EditableLine[]
}>({ id: undefined, materialId: undefined, planQty: undefined, planStart: '', planEnd: '', remark: '', lines: [] })

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function addLine() {
  form.lines.push({ materialId: undefined, requireQty: undefined })
}

const totalRequire = computed(() => form.lines.reduce((s, l) => s + Number(l.requireQty || 0), 0))

async function openEdit(id?: string) {
  if (materialOptions.value.length === 0) {
    materialOptions.value = await listMaterialOptions()
  }
  form.id = undefined
  form.materialId = undefined
  form.planQty = undefined
  form.planStart = today()
  form.planEnd = today()
  form.remark = ''
  form.lines = []
  if (id) {
    const d = await getWorkOrderDetail(id)
    form.id = d.id
    form.materialId = d.materialId
    form.planQty = Number(d.planQty)
    form.planStart = d.planStart
    form.planEnd = d.planEnd
    form.remark = d.remark
    form.lines = (d.lines ?? []).map(l => ({ materialId: l.materialId, requireQty: Number(l.requireQty) }))
  } else {
    addLine()
  }
  editVisible.value = true
}

/** 前端校验：与后端规则对齐，提前拦截明显错误 */
function validate(): string | null {
  if (!form.materialId) return '请选择产出物料'
  if (!form.planQty || form.planQty <= 0) return '计划生产数量必须大于 0'
  if (!form.planStart) return '请选择计划开工日期'
  if (!form.planEnd) return '请选择计划完工日期'
  if (form.planEnd < form.planStart) return '计划完工日期不能早于计划开工日期'
  if (form.lines.length === 0) return '至少需要一行用料明细'
  const seen = new Set<string>()
  for (const [i, l] of form.lines.entries()) {
    if (!l.materialId) return `第 ${i + 1} 行：请选择用料物料`
    if (l.materialId === form.materialId) return `第 ${i + 1} 行：用料物料不能与产出物料相同`
    if (seen.has(l.materialId)) return `第 ${i + 1} 行：用料物料与前面行重复`
    seen.add(l.materialId)
    if (!l.requireQty || l.requireQty <= 0) return `第 ${i + 1} 行：需求数量必须大于 0`
  }
  return null
}

async function onSave() {
  const err = validate()
  if (err) { ElMessage.warning(err); return }
  saving.value = true
  try {
    const payload = {
      id: form.id,
      materialId: form.materialId!,
      planQty: form.planQty!,
      planStart: form.planStart,
      planEnd: form.planEnd,
      remark: form.remark,
      lines: form.lines.map(l => ({ materialId: l.materialId!, requireQty: l.requireQty! }))
    }
    if (form.id) {
      await updateWorkOrder(payload)
      ElMessage.success('修改成功')
    } else {
      await createWorkOrder(payload)
      ElMessage.success('创建成功（草稿状态，下达后可领料）')
    }
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

// ==================== 详情 / 下达 / 关闭 / 删除 ====================

const detailVisible = ref(false)
const detail = ref<WorkOrderVO | null>(null)

async function openDetail(id: string) {
  detail.value = await getWorkOrderDetail(id)
  detailVisible.value = true
}

async function onRelease(row: WorkOrderVO) {
  await ElMessageBox.confirm(`下达后用料明细锁定不可修改，可开始领料。确认下达 ${row.woNo}？`, '下达确认', { type: 'warning' })
  await releaseWorkOrder(row.id)
  ElMessage.success('已下达')
  load()
}

async function onClose(row: WorkOrderVO) {
  await ElMessageBox.confirm(`确认关闭 ${row.woNo}？关闭后不可再领料 / 完工入库。`, '关闭确认', { type: 'warning' })
  await closeWorkOrder(row.id)
  ElMessage.success('已关闭')
  load()
}

async function onDelete(row: WorkOrderVO) {
  await ElMessageBox.confirm(`确认删除草稿工单 ${row.woNo}？`, '删除确认', { type: 'error' })
  await deleteWorkOrder(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  materialOptions.value = await listMaterialOptions()
  load()
})
</script>

<style scoped>
.page-card { margin: 12px; }
.toolbar { margin-bottom: 12px; }
.tip { margin-left: 12px; color: #909399; font-size: 12px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.lines-wrap { width: 100%; }
.lines-footer { display: flex; justify-content: space-between; align-items: center; margin-top: 8px; }
.totals { color: #606266; font-size: 13px; }
.opt-sub { display: block; color: #909399; font-size: 12px; }
.opt-sub-inline { float: right; color: #909399; font-size: 12px; }
.warn-text { color: #e6a23c; font-weight: 600; }
</style>
