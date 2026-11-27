<template>
  <el-card shadow="never" class="page-card">
    <!-- 筛选区 -->
    <el-form :inline="true" @submit.prevent>
      <el-form-item label="完工单号">
        <el-input v-model="query.keyword" placeholder="单号模糊查询" clearable style="width: 180px" @keyup.enter="load(1)" />
      </el-form-item>
      <el-form-item label="来源工单">
        <el-select v-model="query.workOrderId" placeholder="全部" clearable filterable style="width: 230px">
          <el-option v-for="o in workOrderOptions" :key="o.id" :label="`${o.woNo} ${o.materialName}`" :value="o.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="入库仓库">
        <el-select v-model="query.warehouseId" placeholder="全部" clearable style="width: 160px">
          <el-option v-for="w in warehouseOptions" :key="w.id" :label="w.warehouseName" :value="w.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
          <el-option v-for="(v, k) in COMPLETION_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
      </el-form-item>
      <el-form-item label="完工日期">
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
      <el-button type="primary" icon="Plus" @click="openEdit()">新增完工单</el-button>
      <span class="tip">来源工单：已下达 / 生产中的工单；单位成本由后端按领料成本估算。</span>
    </div>

    <!-- 列表 -->
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="completionNo" label="完工单号" width="160" fixed />
      <el-table-column prop="workOrderNo" label="工单号" width="160" show-overflow-tooltip />
      <el-table-column label="产出物料" min-width="190" show-overflow-tooltip>
        <template #default="{ row }">
          <span>{{ row.materialCode }} {{ row.materialName }}</span>
          <span class="opt-sub">{{ row.spec }} / {{ row.unitName }}</span>
        </template>
      </el-table-column>
      <el-table-column label="入库数量" width="105" align="right">
        <template #default="{ row }">{{ Number(row.qty).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="单位成本" width="105" align="right">
        <template #default="{ row }">{{ row.status === 1 ? Number(row.unitCost).toFixed(4) : '—' }}</template>
      </el-table-column>
      <el-table-column label="成本合计(元)" width="120" align="right">
        <template #default="{ row }">{{ row.status === 1 ? Number(row.totalCost).toFixed(2) : '—' }}</template>
      </el-table-column>
      <el-table-column prop="warehouseName" label="入库仓库" width="130" show-overflow-tooltip />
      <el-table-column prop="completeDate" label="完工日期" width="110" align="center" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="COMPLETION_STATUS[row.status as keyof typeof COMPLETION_STATUS]?.type" disable-transitions>
            {{ COMPLETION_STATUS[row.status as keyof typeof COMPLETION_STATUS]?.label ?? row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="160" />
      <el-table-column label="操作" width="190" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDetail(row.id)">详情</el-button>
          <template v-if="row.status === 0">
            <el-button link type="primary" size="small" @click="openEdit(row.id)">编辑</el-button>
            <el-button link type="success" size="small" @click="onAudit(row)">审核入库</el-button>
            <el-button link type="danger" size="small" @click="onDelete(row)">删除</el-button>
          </template>
        </template>
      </el-table-column>
      <template #empty>暂无完工单，点击「新增完工单」登记成品完工入库</template>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="total"
      v-model:current-page="query.pageNo" v-model:page-size="query.pageSize"
      :page-sizes="[10, 20, 50]" @current-change="load()" @size-change="load(1)" />

    <!-- 新增 / 编辑弹窗 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑完工单' : '新增完工单'" width="900px" top="6vh" destroy-on-close>
      <el-form label-width="96px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="来源工单" required>
              <el-select v-model="form.workOrderId" placeholder="选择已下达 / 生产中的工单" filterable
                :teleported="false" style="width: 100%" @change="onWorkOrderChange">
                <el-option v-for="o in workOrderOptions" :key="o.id" :value="o.id"
                  :label="`${o.woNo} | ${o.materialName} | 未完工 ${Number(o.remainQty).toFixed(2)}`" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="7">
            <el-form-item label="入库仓库" required>
              <el-select v-model="form.warehouseId" placeholder="选择成品仓" :teleported="false" style="width: 100%">
                <el-option v-for="w in warehouseOptions" :key="w.id" :label="`${w.warehouseCode} ${w.warehouseName}`" :value="w.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="5">
            <el-form-item label="完工日期" required>
              <el-date-picker v-model="form.completeDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-descriptions v-if="currentWorkOrder" :column="4" border size="small" style="margin-bottom: 12px">
          <el-descriptions-item label="工单号">{{ currentWorkOrder.woNo }}</el-descriptions-item>
          <el-descriptions-item label="产出物料">{{ currentWorkOrder.materialCode }} {{ currentWorkOrder.materialName }}</el-descriptions-item>
          <el-descriptions-item label="计划数量">{{ Number(currentWorkOrder.planQty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="已完工">{{ Number(currentWorkOrder.finishedQty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="未完工">{{ Number(currentWorkOrder.remainQty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="规格">{{ currentWorkOrder.spec || '—' }}</el-descriptions-item>
          <el-descriptions-item label="单位">{{ currentWorkOrder.unitName }}</el-descriptions-item>
          <el-descriptions-item label="本次可完工上限">{{ maxQty.toFixed(2) }}</el-descriptions-item>
        </el-descriptions>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="完工数量" required>
              <el-input-number v-model="form.qty" :min="0" :max="maxQty" :precision="4" :controls="false"
                style="width: 100%" placeholder="> 0" :disabled="!form.workOrderId" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="备注">
              <el-input v-model="form.remark" maxlength="255" placeholder="选填，255 字以内" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-alert type="info" :closable="false" show-icon
          title="单位成本与成本合计不在此填写：审核入库时后端按该工单领料成本估算，并增加成品库存。" />
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存（草稿）</el-button>
      </template>
    </el-dialog>

    <!-- 详情弹窗（只读） -->
    <el-dialog v-model="detailVisible" :title="`完工单详情 ${detail?.completionNo ?? ''}`" width="860px" top="6vh">
      <template v-if="detail">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="完工单号">{{ detail.completionNo }}</el-descriptions-item>
          <el-descriptions-item label="来源工单">{{ detail.workOrderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="COMPLETION_STATUS[detail.status as keyof typeof COMPLETION_STATUS]?.type" disable-transitions>
              {{ COMPLETION_STATUS[detail.status as keyof typeof COMPLETION_STATUS]?.label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="产出物料">{{ detail.materialCode }} {{ detail.materialName }}</el-descriptions-item>
          <el-descriptions-item label="规格">{{ detail.spec || '—' }}</el-descriptions-item>
          <el-descriptions-item label="单位">{{ detail.unitName }}</el-descriptions-item>
          <el-descriptions-item label="完工数量">{{ Number(detail.qty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="单位成本">
            {{ detail.status === 1 ? Number(detail.unitCost).toFixed(4) : '审核后估算' }}
          </el-descriptions-item>
          <el-descriptions-item label="成本合计">
            {{ detail.status === 1 ? `¥ ${Number(detail.totalCost).toFixed(2)}` : '审核后估算' }}
          </el-descriptions-item>
          <el-descriptions-item label="入库仓库">{{ detail.warehouseCode }} {{ detail.warehouseName }}</el-descriptions-item>
          <el-descriptions-item label="完工日期">{{ detail.completeDate }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ detail.createTime }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="3">{{ detail.remark || '—' }}</el-descriptions-item>
        </el-descriptions>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listWarehouseOptions } from '@/api/platform'
import type { WarehouseOptionVO } from '@/api/platform'
import {
  COMPLETION_STATUS, pageCompletion, getCompletionDetail, createCompletion,
  updateCompletion, auditCompletion, deleteCompletion,
  pageWorkOrder, getWorkOrderDetail
} from '@/api/production'
import type { CompletionVO, WorkOrderVO } from '@/api/production'

const loading = ref(false)
const rows = ref<CompletionVO[]>([])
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
/** 可选来源工单：已下达(1) / 生产中(2) */
const workOrderOptions = ref<WorkOrderVO[]>([])

async function load(pageNo?: number) {
  if (pageNo) query.pageNo = pageNo
  loading.value = true
  try {
    const res = await pageCompletion({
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
/** 编辑草稿时该单已填数量：草稿未过账，可完工上限需加上它 */
const originalQty = ref(0)

const form = reactive<{
  id?: string
  workOrderId?: string
  warehouseId?: string
  qty?: number
  completeDate: string
  remark: string
}>({ id: undefined, workOrderId: undefined, warehouseId: undefined, qty: undefined, completeDate: '', remark: '' })

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** 本次可完工上限 = 工单未完工数量 + 本草稿已填数量 */
const maxQty = ref(0)

function refreshMaxQty() {
  maxQty.value = Number(currentWorkOrder.value?.remainQty || 0) + Number(originalQty.value || 0)
}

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
  form.qty = undefined
  form.completeDate = today()
  form.remark = ''
  currentWorkOrder.value = null
  originalQty.value = 0
  maxQty.value = 0

  if (id) {
    const d = await getCompletionDetail(id)
    form.id = d.id
    form.workOrderId = d.workOrderId
    form.warehouseId = d.warehouseId
    form.qty = Number(d.qty)
    form.completeDate = d.completeDate
    form.remark = d.remark
    originalQty.value = Number(d.qty)
    const wo = await getWorkOrderDetail(d.workOrderId)
    ensureWorkOrderOption(wo)
    currentWorkOrder.value = wo
    refreshMaxQty()
  }
  editVisible.value = true
}

/** 选择来源工单：默认带出全部未完工数量 */
async function onWorkOrderChange(workOrderId?: string) {
  originalQty.value = 0
  if (!workOrderId) {
    currentWorkOrder.value = null
    maxQty.value = 0
    form.qty = undefined
    return
  }
  const wo = await getWorkOrderDetail(workOrderId)
  ensureWorkOrderOption(wo)
  currentWorkOrder.value = wo
  refreshMaxQty()
  form.qty = Number(wo.remainQty)
}

/** 编辑草稿时来源工单可能已完工 / 关闭（不在可选下拉中），补一条选项用于回显 */
function ensureWorkOrderOption(wo: WorkOrderVO) {
  if (!workOrderOptions.value.some(o => o.id === wo.id)) {
    workOrderOptions.value.unshift(wo)
  }
}

/** 前端校验：与后端规则对齐，提前拦截明显错误 */
function validate(): string | null {
  if (!form.workOrderId) return '请选择来源工单'
  if (!form.warehouseId) return '请选择入库仓库'
  if (!form.completeDate) return '请选择完工日期'
  if (!form.qty || form.qty <= 0) return '完工数量必须大于 0'
  if (form.qty > maxQty.value) return `完工数量超过工单未完工数量（上限 ${maxQty.value}）`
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
      qty: form.qty!,
      completeDate: form.completeDate,
      remark: form.remark
    }
    if (form.id) {
      await updateCompletion(payload)
      ElMessage.success('修改成功')
    } else {
      await createCompletion(payload)
      ElMessage.success('创建成功（草稿状态，审核后入库）')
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
const detail = ref<CompletionVO | null>(null)

async function openDetail(id: string) {
  detail.value = await getCompletionDetail(id)
  detailVisible.value = true
}

async function onAudit(row: CompletionVO) {
  await ElMessageBox.confirm(
    `审核后将增加成品库存、按领料成本估算单位成本，并回写工单已完工数量（达标转已完工），操作不可撤销。确认审核 ${row.completionNo}？`,
    '审核入库确认',
    { type: 'warning' }
  )
  await auditCompletion(row.id)
  ElMessage.success('审核成功，成品已入库')
  await loadWorkOrderOptions()
  load()
}

async function onDelete(row: CompletionVO) {
  await ElMessageBox.confirm(`确认删除草稿单 ${row.completionNo}？`, '删除确认', { type: 'error' })
  await deleteCompletion(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  warehouseOptions.value = await listWarehouseOptions()
  await loadWorkOrderOptions()
  load()
})
</script>

<style scoped>
.page-card { margin: 12px; }
.toolbar { margin-bottom: 12px; }
.tip { margin-left: 12px; color: #909399; font-size: 12px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.opt-sub { display: block; color: #909399; font-size: 12px; }
</style>
