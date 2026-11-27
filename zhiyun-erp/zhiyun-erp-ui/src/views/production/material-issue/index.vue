<template>
  <el-card shadow="never" class="page-card">
    <!-- 筛选区 -->
    <el-form :inline="true" @submit.prevent>
      <el-form-item label="领料单号">
        <el-input v-model="query.keyword" placeholder="单号模糊查询" clearable style="width: 180px" @keyup.enter="load(1)" />
      </el-form-item>
      <el-form-item label="来源工单">
        <el-select v-model="query.workOrderId" placeholder="全部" clearable filterable style="width: 230px">
          <el-option v-for="o in workOrderOptions" :key="o.id" :label="`${o.woNo} ${o.materialName}`" :value="o.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="领料仓库">
        <el-select v-model="query.warehouseId" placeholder="全部" clearable style="width: 160px">
          <el-option v-for="w in warehouseOptions" :key="w.id" :label="w.warehouseName" :value="w.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
          <el-option v-for="(v, k) in ISSUE_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
      </el-form-item>
      <el-form-item label="领料日期">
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
      <el-button type="primary" icon="Plus" @click="openEdit()">新增领料单</el-button>
      <span class="tip">来源工单：已下达 / 生产中的工单，明细自动带出工单剩余待领用料。</span>
    </div>

    <!-- 列表 -->
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="issueNo" label="领料单号" width="160" fixed />
      <el-table-column prop="workOrderNo" label="工单号" width="160" show-overflow-tooltip />
      <el-table-column prop="productName" label="产出物料" min-width="160" show-overflow-tooltip />
      <el-table-column prop="warehouseName" label="领料仓库" width="130" show-overflow-tooltip />
      <el-table-column prop="issueDate" label="领料日期" width="110" align="center" />
      <el-table-column prop="lineCount" label="明细行" width="80" align="center" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="ISSUE_STATUS[row.status as keyof typeof ISSUE_STATUS]?.type" disable-transitions>
            {{ ISSUE_STATUS[row.status as keyof typeof ISSUE_STATUS]?.label ?? row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="160" />
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDetail(row.id)">详情</el-button>
          <template v-if="row.status === 0">
            <el-button link type="primary" size="small" @click="openEdit(row.id)">编辑</el-button>
            <el-button link type="success" size="small" @click="onAudit(row)">审核领料</el-button>
            <el-button link type="danger" size="small" @click="onDelete(row)">删除</el-button>
          </template>
        </template>
      </el-table-column>
      <template #empty>暂无领料单，点击「新增领料单」从已下达工单领料</template>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="total"
      v-model:current-page="query.pageNo" v-model:page-size="query.pageSize"
      :page-sizes="[10, 20, 50]" @current-change="load()" @size-change="load(1)" />

    <!-- 新增 / 编辑弹窗 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑领料单' : '新增领料单'" width="1060px" top="5vh" destroy-on-close>
      <el-form label-width="92px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="来源工单" required>
              <el-select v-model="form.workOrderId" placeholder="选择已下达 / 生产中的工单" filterable
                :teleported="false" style="width: 100%" @change="onWorkOrderChange">
                <el-option v-for="o in workOrderOptions" :key="o.id" :value="o.id"
                  :label="`${o.woNo} | ${o.materialName} | 计划 ${Number(o.planQty).toFixed(2)}`" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="7">
            <el-form-item label="领料仓库" required>
              <el-select v-model="form.warehouseId" placeholder="选择仓库" :teleported="false" style="width: 100%"
                @change="onWarehouseChange">
                <el-option v-for="w in warehouseOptions" :key="w.id" :label="`${w.warehouseCode} ${w.warehouseName}`" :value="w.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="5">
            <el-form-item label="领料日期" required>
              <el-date-picker v-model="form.issueDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="255" placeholder="选填，255 字以内" />
        </el-form-item>

        <!-- 明细行 -->
        <el-form-item label="领料明细" required>
          <div class="lines-wrap">
            <el-descriptions v-if="currentWorkOrder" :column="4" border size="small" style="margin-bottom: 8px">
              <el-descriptions-item label="来源工单">{{ currentWorkOrder.woNo }}</el-descriptions-item>
              <el-descriptions-item label="产出物料">{{ currentWorkOrder.materialName }}</el-descriptions-item>
              <el-descriptions-item label="计划数量">{{ Number(currentWorkOrder.planQty).toFixed(2) }}</el-descriptions-item>
              <el-descriptions-item label="未完工">{{ Number(currentWorkOrder.remainQty).toFixed(2) }}</el-descriptions-item>
            </el-descriptions>

            <el-empty v-if="!form.workOrderId" description="请先选择来源工单，系统自动带出剩余待领用料" :image-size="60" />
            <el-table v-else :data="form.lines" border size="small">
              <el-table-column label="物料" min-width="210">
                <template #default="{ row }">
                  <div class="material-cell">
                    <span>{{ row.materialCode }} {{ row.materialName }}</span>
                    <span class="opt-sub">{{ row.spec }} / {{ row.unitName }}</span>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="需求" width="85" align="right">
                <template #default="{ row }">{{ Number(row.requireQty).toFixed(2) }}</template>
              </el-table-column>
              <el-table-column label="已领" width="85" align="right">
                <template #default="{ row }">{{ Number(row.issuedQty).toFixed(2) }}</template>
              </el-table-column>
              <el-table-column label="可领上限" width="95" align="right">
                <template #default="{ row }">{{ maxQtyOf(row).toFixed(2) }}</template>
              </el-table-column>
              <el-table-column label="本次领用" width="130">
                <template #default="{ row }">
                  <el-input-number v-model="row.qty" :min="0" :max="maxQtyOf(row)" :precision="4" :controls="false"
                    style="width: 100%" placeholder="> 0" />
                </template>
              </el-table-column>
              <el-table-column label="领料货位" width="180">
                <template #default="{ row }">
                  <el-select v-model="row.locationId" placeholder="可不指定" clearable :teleported="false" style="width: 100%">
                    <el-option v-for="l in filteredLocations" :key="l.id" :label="`${l.locationCode} ${l.locationName}`" :value="l.id" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column label="" width="55" align="center">
                <template #default="{ $index }">
                  <el-button link type="danger" icon="Delete" @click="form.lines.splice($index, 1)" />
                </template>
              </el-table-column>
            </el-table>
            <div class="lines-footer">
              <span class="totals">
                领料合计数量：<b>{{ totalQty.toFixed(2) }}</b>
                &nbsp;&nbsp;明细行数：<b>{{ form.lines.length }}</b>
              </span>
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
    <el-dialog v-model="detailVisible" :title="`领料单详情 ${detail?.issueNo ?? ''}`" width="960px" top="5vh">
      <template v-if="detail">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="领料单号">{{ detail.issueNo }}</el-descriptions-item>
          <el-descriptions-item label="来源工单">{{ detail.workOrderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="ISSUE_STATUS[detail.status as keyof typeof ISSUE_STATUS]?.type" disable-transitions>
              {{ ISSUE_STATUS[detail.status as keyof typeof ISSUE_STATUS]?.label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="产出物料">{{ detail.productName }}</el-descriptions-item>
          <el-descriptions-item label="领料仓库">{{ detail.warehouseCode }} {{ detail.warehouseName }}</el-descriptions-item>
          <el-descriptions-item label="领料日期">{{ detail.issueDate }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ detail.createTime }}</el-descriptions-item>
          <el-descriptions-item label="明细行数">{{ detail.lineCount }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ detail.remark || '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="detail.lines ?? []" border size="small" style="margin-top: 12px">
          <el-table-column prop="lineNo" label="#" width="50" align="center" />
          <el-table-column prop="sourceLineNo" label="工单行号" width="80" align="center" />
          <el-table-column prop="materialCode" label="物料编码" width="110" />
          <el-table-column prop="materialName" label="物料名称" min-width="150" show-overflow-tooltip />
          <el-table-column prop="spec" label="规格" width="110" show-overflow-tooltip />
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
          <el-table-column label="领用数量" width="100" align="right">
            <template #default="{ row }">{{ Number(row.qty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="货位" width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ row.locationCode ? `${row.locationCode} ${row.locationName}` : '—' }}</template>
          </el-table-column>
        </el-table>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listLocationOptions, listWarehouseOptions } from '@/api/platform'
import type { LocationOptionVO, WarehouseOptionVO } from '@/api/platform'
import {
  ISSUE_STATUS, pageMaterialIssue, getMaterialIssueDetail, createMaterialIssue,
  updateMaterialIssue, auditMaterialIssue, deleteMaterialIssue,
  pageWorkOrder, getWorkOrderDetail
} from '@/api/production'
import type { IssueLineVO, IssueVO, WorkOrderVO } from '@/api/production'

/** 可编辑领料行：物料与需求由工单带出，本次领用数量与货位可改 */
interface EditableLine {
  sourceLineId: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  requireQty: number
  issuedQty: number
  /** 工单层面剩余待领 = 需求 − 已领（不含当前草稿） */
  remainQty: number
  /** 当前草稿中该行已填数量：编辑时用于放宽可领上限 */
  baseQty: number
  qty?: number
  locationId?: string
}

const loading = ref(false)
const rows = ref<IssueVO[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  keyword: '',
  workOrderId: undefined as string | undefined,
  warehouseId: undefined as string | undefined,
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

const warehouseOptions = ref<WarehouseOptionVO[]>([])
const locationOptions = ref<LocationOptionVO[]>([])
/** 可选来源工单：已下达(1) / 生产中(2) */
const workOrderOptions = ref<WorkOrderVO[]>([])

async function load(pageNo?: number) {
  if (pageNo) query.pageNo = pageNo
  loading.value = true
  try {
    const res = await pageMaterialIssue({
      keyword: query.keyword || undefined,
      workOrderId: query.workOrderId,
      warehouseId: query.warehouseId,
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
  query.workOrderId = undefined
  query.warehouseId = undefined
  query.status = undefined
  dateRange.value = null
  load(1)
}

/** 加载可领料工单下拉：已下达 + 生产中 */
async function loadWorkOrderOptions() {
  const [released, producing] = await Promise.all([
    pageWorkOrder({ status: 1, pageNo: 1, pageSize: 500 }),
    pageWorkOrder({ status: 2, pageNo: 1, pageSize: 500 })
  ])
  workOrderOptions.value = [...released.records, ...producing.records]
}

// ==================== 新增 / 编辑 ====================

const editVisible = ref(false)
const saving = ref(false)
const currentWorkOrder = ref<WorkOrderVO | null>(null)

const form = reactive<{
  id?: string
  workOrderId?: string
  warehouseId?: string
  issueDate: string
  remark: string
  lines: EditableLine[]
}>({ id: undefined, workOrderId: undefined, warehouseId: undefined, issueDate: '', remark: '', lines: [] })

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** 本次可领上限：工单剩余 + 草稿已填（编辑场景） */
function maxQtyOf(row: EditableLine) {
  return Number(row.remainQty || 0) + Number(row.baseQty || 0)
}

const totalQty = computed(() => form.lines.reduce((s, l) => s + Number(l.qty || 0), 0))

/** 货位按当前领料仓库过滤 */
const filteredLocations = computed(() => locationOptions.value.filter(l => l.warehouseId === form.warehouseId))

async function openEdit(id?: string) {
  if (warehouseOptions.value.length === 0) {
    warehouseOptions.value = await listWarehouseOptions()
  }
  if (workOrderOptions.value.length === 0) {
    await loadWorkOrderOptions()
  }

  form.id = undefined
  form.workOrderId = undefined
  form.warehouseId = undefined
  form.issueDate = today()
  form.remark = ''
  form.lines = []
  currentWorkOrder.value = null

  if (id) {
    const d = await getMaterialIssueDetail(id)
    form.id = d.id
    form.workOrderId = d.workOrderId
    form.warehouseId = d.warehouseId
    form.issueDate = d.issueDate
    form.remark = d.remark
    await fillLinesFromWorkOrder(d.workOrderId, d.lines ?? [])
  }
  editVisible.value = true
}

/** 选择来源工单后带出剩余待领明细 */
async function onWorkOrderChange(workOrderId?: string) {
  if (!workOrderId) {
    form.lines = []
    currentWorkOrder.value = null
    return
  }
  await fillLinesFromWorkOrder(workOrderId)
}

/**
 * 按工单用料行构造可编辑行。
 * existingLines 非空表示编辑草稿：保留草稿已填数量与货位，只叠加当前工单的领用进度。
 */
async function fillLinesFromWorkOrder(workOrderId: string, existingLines?: IssueLineVO[]) {
  const wo = await getWorkOrderDetail(workOrderId)
  ensureWorkOrderOption(wo)
  currentWorkOrder.value = wo

  const existingMap = new Map((existingLines ?? []).map(l => [l.sourceLineId, l]))
  form.lines = (wo.lines ?? [])
    .filter(line => Number(line.remainQty) > 0 || existingMap.has(line.id))
    .map(line => {
      const existing = existingMap.get(line.id)
      return {
        sourceLineId: line.id,
        materialId: line.materialId,
        materialCode: line.materialCode,
        materialName: line.materialName,
        spec: line.spec,
        unitName: line.unitName,
        requireQty: Number(line.requireQty),
        issuedQty: Number(line.issuedQty),
        remainQty: Number(line.remainQty),
        baseQty: existing ? Number(existing.qty) : 0,
        qty: existing ? Number(existing.qty) : Number(line.remainQty),
        // 后端未指定货位时返回字符串 "0"，前端按未选处理
        locationId: existing?.locationId && existing.locationId !== '0' ? existing.locationId : undefined
      }
    })
}

/** 编辑草稿时来源工单可能已完工 / 关闭（不在可选下拉中），补一条选项用于回显 */
function ensureWorkOrderOption(wo: WorkOrderVO) {
  if (!workOrderOptions.value.some(o => o.id === wo.id)) {
    workOrderOptions.value.unshift(wo)
  }
}

/** 切换仓库后，已选货位不属于新仓库的自动清空 */
function onWarehouseChange() {
  for (const line of form.lines) {
    if (!line.locationId) continue
    const loc = locationOptions.value.find(l => l.id === line.locationId)
    if (!loc || loc.warehouseId !== form.warehouseId) {
      line.locationId = undefined
    }
  }
}

/** 前端校验：与后端规则对齐，提前拦截明显错误 */
function validate(): string | null {
  if (!form.workOrderId) return '请选择来源工单'
  if (!form.warehouseId) return '请选择领料仓库'
  if (!form.issueDate) return '请选择领料日期'
  if (form.lines.length === 0) return '至少需要一行领料明细'
  for (const [i, l] of form.lines.entries()) {
    if (!l.qty || l.qty <= 0) return `第 ${i + 1} 行：本次领用数量必须大于 0`
    if (l.qty > maxQtyOf(l)) return `第 ${i + 1} 行：领用数量超过工单剩余需求（上限 ${maxQtyOf(l)}）`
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
      workOrderId: form.workOrderId!,
      warehouseId: form.warehouseId!,
      issueDate: form.issueDate,
      remark: form.remark,
      lines: form.lines.map(l => ({
        sourceLineId: l.sourceLineId,
        materialId: l.materialId,
        qty: l.qty!,
        locationId: l.locationId
      }))
    }
    if (form.id) {
      await updateMaterialIssue(payload)
      ElMessage.success('修改成功')
    } else {
      await createMaterialIssue(payload)
      ElMessage.success('创建成功（草稿状态，审核后领料出库）')
    }
    editVisible.value = false
    await loadWorkOrderOptions()
    load()
  } finally {
    saving.value = false
  }
}

// ==================== 详情 / 审核 / 删除 ====================

const detailVisible = ref(false)
const detail = ref<IssueVO | null>(null)

async function openDetail(id: string) {
  detail.value = await getMaterialIssueDetail(id)
  detailVisible.value = true
}

async function onAudit(row: IssueVO) {
  await ElMessageBox.confirm(
    `审核后将扣减领料仓库库存、回写工单已领用数量，工单转入生产中，操作不可撤销。确认审核 ${row.issueNo}？`,
    '审核领料确认',
    { type: 'warning' }
  )
  await auditMaterialIssue(row.id)
  ElMessage.success('审核成功，库存已出库')
  await loadWorkOrderOptions()
  load()
}

async function onDelete(row: IssueVO) {
  await ElMessageBox.confirm(`确认删除草稿单 ${row.issueNo}？`, '删除确认', { type: 'error' })
  await deleteMaterialIssue(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  const [warehouses, locations] = await Promise.all([listWarehouseOptions(), listLocationOptions()])
  warehouseOptions.value = warehouses
  locationOptions.value = locations
  await loadWorkOrderOptions()
  load()
})
</script>

<style scoped>
.page-card { margin: 12px; }
.toolbar { margin-bottom: 12px; }
.tip { margin-left: 12px; color: #909399; font-size: 12px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.lines-wrap { width: 100%; }
.lines-footer { display: flex; justify-content: flex-end; align-items: center; margin-top: 8px; }
.totals { color: #606266; font-size: 13px; }
.opt-sub { display: block; color: #909399; font-size: 12px; }
.material-cell span { display: block; }
</style>
