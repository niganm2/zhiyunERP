<template>
  <el-card shadow="never" class="page-card">
    <!-- 筛选区 -->
    <el-form :inline="true" @submit.prevent>
      <el-form-item label="入库单号">
        <el-input v-model="query.keyword" placeholder="单号模糊查询" clearable style="width: 180px" @keyup.enter="load(1)" />
      </el-form-item>
      <el-form-item label="供应商">
        <el-select v-model="query.supplierId" placeholder="全部" clearable filterable style="width: 190px">
          <el-option v-for="s in supplierOptions" :key="s.id" :label="s.supplierName" :value="s.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="仓库">
        <el-select v-model="query.warehouseId" placeholder="全部" clearable style="width: 170px">
          <el-option v-for="w in warehouseOptions" :key="w.id" :label="w.warehouseName" :value="w.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="(v, k) in PUR_INBOUND_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
      </el-form-item>
      <el-form-item label="入库日期">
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
      <el-button type="primary" icon="Plus" @click="openEdit()">新增入库单</el-button>
      <span class="tip">选单来源：已审核 / 部分入库的采购订单，明细自动带出剩余可入库数量。</span>
    </div>

    <!-- 列表 -->
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="inboundNo" label="入库单号" width="160" fixed />
      <el-table-column prop="sourceDocNo" label="采购订单号" width="160" show-overflow-tooltip />
      <el-table-column prop="supplierName" label="供应商" min-width="160" show-overflow-tooltip />
      <el-table-column prop="warehouseName" label="收货仓库" width="130" show-overflow-tooltip />
      <el-table-column prop="inboundDate" label="入库日期" width="110" align="center" />
      <el-table-column label="合计数量" width="110" align="right">
        <template #default="{ row }">{{ Number(row.totalQty).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="合计金额(元)" width="120" align="right">
        <template #default="{ row }">{{ Number(row.totalAmount).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="lineCount" label="明细行" width="80" align="center" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="PUR_INBOUND_STATUS[row.status as keyof typeof PUR_INBOUND_STATUS]?.type" disable-transitions>
            {{ PUR_INBOUND_STATUS[row.status as keyof typeof PUR_INBOUND_STATUS]?.label ?? row.status }}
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
      <template #empty>暂无采购入库单，点击「新增入库单」从已审核采购订单生成</template>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="total"
      v-model:current-page="query.pageNo" v-model:page-size="query.pageSize"
      :page-sizes="[10, 20, 50]" @current-change="load()" @size-change="load(1)" />

    <!-- 新增 / 编辑弹窗 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑采购入库单' : '新增采购入库单'" width="1000px" top="5vh" destroy-on-close>
      <el-form label-width="96px">
        <el-row :gutter="16">
          <el-col :span="11">
            <el-form-item label="来源订单" required>
              <el-select v-model="form.sourceOrderId" placeholder="选择已审核 / 部分入库的采购订单" filterable
                :teleported="false" style="width: 100%" @change="onOrderChange">
                <el-option v-for="o in orderOptions" :key="o.id" :value="o.id"
                  :label="`${o.orderNo} | ${o.supplierName} | ¥${Number(o.totalAmount).toFixed(2)}`" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="7">
            <el-form-item label="收货仓库" required>
              <el-select v-model="form.warehouseId" placeholder="选择仓库" :teleported="false" style="width: 100%"
                @change="onWarehouseChange">
                <el-option v-for="w in warehouseOptions" :key="w.id" :label="`${w.warehouseCode} ${w.warehouseName}`" :value="w.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="入库日期" required>
              <el-date-picker v-model="form.inboundDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="11">
            <el-form-item label="供应商">
              <el-input :model-value="form.supplierName" disabled placeholder="选择来源订单后自动带出" />
            </el-form-item>
          </el-col>
          <el-col :span="13">
            <el-form-item label="备注">
              <el-input v-model="form.remark" maxlength="255" placeholder="选填，255 字以内" />
            </el-form-item>
          </el-col>
        </el-row>

        <!-- 明细行 -->
        <el-form-item label="入库明细" required>
          <div class="lines-wrap">
            <el-descriptions v-if="form.supplierName" :column="4" border size="small" style="margin-bottom: 8px">
              <el-descriptions-item label="来源订单">{{ currentOrderNo || '—' }}</el-descriptions-item>
              <el-descriptions-item label="订单合计数量">{{ Number(orderTotalQty).toFixed(2) }}</el-descriptions-item>
              <el-descriptions-item label="订单合计金额">¥ {{ Number(orderTotalAmount).toFixed(2) }}</el-descriptions-item>
              <el-descriptions-item label="明细行数">{{ form.lines.length }}</el-descriptions-item>
            </el-descriptions>

            <el-empty v-if="!form.sourceOrderId" description="请先选择来源采购订单，系统自动带出剩余可入库明细" :image-size="60" />
            <el-table v-else :data="form.lines" border size="small">
              <el-table-column label="物料" min-width="200">
                <template #default="{ row }">
                  <div class="material-cell">
                    <span>{{ row.materialCode }} {{ row.materialName }}</span>
                    <span class="opt-sub">{{ row.spec }} / {{ row.unitName }}</span>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="订单数量" width="90" align="right">
                <template #default="{ row }">{{ Number(row.orderQty).toFixed(2) }}</template>
              </el-table-column>
              <el-table-column label="已入库" width="90" align="right">
                <template #default="{ row }">{{ Number(row.receivedQty).toFixed(2) }}</template>
              </el-table-column>
              <el-table-column label="本次入库" width="130">
                <template #default="{ row }">
                  <el-input-number v-model="row.qty" :min="0" :max="remainingOf(row)" :precision="4" :controls="false"
                    style="width: 100%" placeholder="> 0" />
                </template>
              </el-table-column>
              <el-table-column label="未税单价" width="120">
                <template #default="{ row }">
                  <el-input-number v-model="row.price" :min="0" :precision="4" :controls="false" style="width: 100%" />
                </template>
              </el-table-column>
              <el-table-column label="货位" width="170">
                <template #default="{ row }">
                  <el-select v-model="row.locationId" placeholder="可不指定" clearable :teleported="false" style="width: 100%">
                    <el-option v-for="l in filteredLocations" :key="l.id" :label="`${l.locationCode} ${l.locationName}`" :value="l.id" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column label="行金额" width="100" align="right">
                <template #default="{ row }">{{ lineAmount(row) }}</template>
              </el-table-column>
              <el-table-column label="" width="50" align="center">
                <template #default="{ $index }">
                  <el-button link type="danger" icon="Delete" @click="form.lines.splice($index, 1)" />
                </template>
              </el-table-column>
            </el-table>
            <div class="lines-footer">
              <span class="totals">
                入库合计数量：<b>{{ totalQty.toFixed(2) }}</b>
                &nbsp;&nbsp;合计金额：<b class="amount">¥ {{ totalAmount.toFixed(2) }}</b>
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
    <el-dialog v-model="detailVisible" :title="`采购入库单详情 ${detail?.inboundNo ?? ''}`" width="960px" top="5vh">
      <template v-if="detail">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="入库单号">{{ detail.inboundNo }}</el-descriptions-item>
          <el-descriptions-item label="来源订单">{{ detail.sourceDocNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="PUR_INBOUND_STATUS[detail.status as keyof typeof PUR_INBOUND_STATUS]?.type" disable-transitions>
              {{ PUR_INBOUND_STATUS[detail.status as keyof typeof PUR_INBOUND_STATUS]?.label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="供应商">{{ detail.supplierCode }} {{ detail.supplierName }}</el-descriptions-item>
          <el-descriptions-item label="收货仓库">{{ detail.warehouseCode }} {{ detail.warehouseName }}</el-descriptions-item>
          <el-descriptions-item label="入库日期">{{ detail.inboundDate }}</el-descriptions-item>
          <el-descriptions-item label="合计数量">{{ Number(detail.totalQty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="合计金额">¥ {{ Number(detail.totalAmount).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ detail.remark || '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="detail.lines ?? []" border size="small" style="margin-top: 12px">
          <el-table-column type="index" label="#" width="50" align="center" />
          <el-table-column prop="materialCode" label="物料编码" width="110" />
          <el-table-column prop="materialName" label="物料名称" min-width="150" show-overflow-tooltip />
          <el-table-column prop="spec" label="规格" width="110" show-overflow-tooltip />
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
          <el-table-column label="数量" width="90" align="right">
            <template #default="{ row }">{{ Number(row.qty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="单价" width="90" align="right">
            <template #default="{ row }">{{ Number(row.price).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="行金额" width="100" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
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
import { listLocationOptions, listSupplierOptions, listWarehouseOptions } from '@/api/platform'
import type { LocationOptionVO, SupplierOptionVO, WarehouseOptionVO } from '@/api/platform'
import {
  PUR_INBOUND_STATUS, pagePurInbound, getPurInboundDetail, getPurOrderDetail, pagePurOrder,
  createPurInbound, updatePurInbound, auditPurInbound, deletePurInbound
} from '@/api/trade'
import type { PurInboundLineVO, PurInboundVO, PurOrderVO } from '@/api/trade'

/** 可编辑明细行：数量、单价、货位可改，物料与来源行由订单带出不可改 */
interface EditableLine {
  sourceLineId: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  orderQty: number
  receivedQty: number
  qty?: number
  price?: number
  locationId?: string
}

const loading = ref(false)
const rows = ref<PurInboundVO[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  keyword: '',
  supplierId: undefined as string | undefined,
  warehouseId: undefined as string | undefined,
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

const supplierOptions = ref<SupplierOptionVO[]>([])
const warehouseOptions = ref<WarehouseOptionVO[]>([])
const locationOptions = ref<LocationOptionVO[]>([])
/** 可选来源订单：只保留已审核(1) / 部分入库(2) 的采购订单 */
const orderOptions = ref<PurOrderVO[]>([])

async function load(pageNo?: number) {
  if (pageNo) query.pageNo = pageNo
  loading.value = true
  try {
    const res = await pagePurInbound({
      keyword: query.keyword || undefined,
      supplierId: query.supplierId,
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
  query.supplierId = undefined
  query.warehouseId = undefined
  query.status = undefined
  dateRange.value = null
  load(1)
}

/** 加载可入库订单下拉：已审核或部分入库的采购订单 */
async function loadOrderOptions() {
  const res = await pagePurOrder({ pageNo: 1, pageSize: 300 })
  orderOptions.value = res.records.filter(o => o.status === 1 || o.status === 2)
}

// ==================== 新增 / 编辑 ====================

const editVisible = ref(false)
const saving = ref(false)
const currentOrderNo = ref('')
const orderTotalQty = ref(0)
const orderTotalAmount = ref(0)

const form = reactive<{
  id?: string
  sourceOrderId?: string
  warehouseId?: string
  inboundDate: string
  supplierName: string
  remark: string
  lines: EditableLine[]
}>({
  id: undefined, sourceOrderId: undefined, warehouseId: undefined,
  inboundDate: '', supplierName: '', remark: '', lines: []
})

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** 当前行订单剩余可入库数量 = 订单数量 - 已入库数量 */
function remainingOf(row: EditableLine) {
  return Number(row.orderQty || 0) - Number(row.receivedQty || 0)
}

function lineAmount(row: EditableLine) {
  return (Number(row.qty || 0) * Number(row.price || 0)).toFixed(2)
}

const totalQty = computed(() => form.lines.reduce((s, l) => s + Number(l.qty || 0), 0))
const totalAmount = computed(() => form.lines.reduce((s, l) => s + Number(l.qty || 0) * Number(l.price || 0), 0))

/** 货位按当前收货仓库过滤 */
const filteredLocations = computed(() => locationOptions.value.filter(l => l.warehouseId === form.warehouseId))

/** 打开弹窗：无 id 为新增，有 id 为编辑（拉详情回填并重算剩余可入库数量） */
async function openEdit(id?: string) {
  if (warehouseOptions.value.length === 0) {
    warehouseOptions.value = await listWarehouseOptions()
  }
  if (orderOptions.value.length === 0) {
    await loadOrderOptions()
  }

  form.id = undefined
  form.sourceOrderId = undefined
  form.warehouseId = undefined
  form.inboundDate = today()
  form.supplierName = ''
  form.remark = ''
  form.lines = []
  currentOrderNo.value = ''
  orderTotalQty.value = 0
  orderTotalAmount.value = 0

  if (id) {
    const d = await getPurInboundDetail(id)
    form.id = d.id
    form.sourceOrderId = d.sourceOrderId ?? undefined
    form.warehouseId = d.warehouseId
    form.inboundDate = d.inboundDate
    form.remark = d.remark
    form.supplierName = d.supplierName
    if (d.sourceOrderId) {
      // 编辑时按订单行重算剩余数量；草稿自身数量尚未过账，不占用订单已入库数
      await fillLinesFromOrder(d.sourceOrderId, d.lines ?? [])
    }
  }
  editVisible.value = true
}

/** 选择来源订单后带出明细（新增场景：全部剩余可入库行） */
async function onOrderChange(orderId?: string) {
  if (!orderId) {
    form.lines = []
    form.supplierName = ''
    currentOrderNo.value = ''
    return
  }
  await fillLinesFromOrder(orderId)
}

/**
 * 按订单明细构造可编辑行。
 * existingLines 非空表示编辑草稿：保留草稿已填的数量、单价、货位，只叠加订单数量与已入库数量。
 */
async function fillLinesFromOrder(orderId: string, existingLines?: PurInboundLineVO[]) {
  const order = await getPurOrderDetail(orderId)
  ensureOrderOption(order)
  currentOrderNo.value = order.orderNo
  form.supplierName = order.supplierName
  orderTotalQty.value = Number(order.totalQty || 0)
  orderTotalAmount.value = Number(order.totalAmount || 0)

  const orderLineMap = new Map((order.lines ?? []).map(l => [l.id, l]))

  if (existingLines && existingLines.length > 0) {
    form.lines = existingLines.map(line => {
      const orderLine = orderLineMap.get(line.sourceLineId)
      return {
        sourceLineId: line.sourceLineId,
        materialId: line.materialId,
        materialCode: line.materialCode,
        materialName: line.materialName,
        spec: line.spec,
        unitName: line.unitName,
        orderQty: Number(orderLine?.qty || line.qty),
        receivedQty: Number(orderLine?.receivedQty || 0),
        qty: Number(line.qty),
        price: Number(line.price),
        // 后端未指定货位时返回字符串 "0"，前端按未选处理
        locationId: line.locationId && line.locationId !== '0' ? line.locationId : undefined
      }
    })
    return
  }

  form.lines = (order.lines ?? [])
    .filter(line => Number(line.qty) - Number(line.receivedQty) > 0)
    .map(line => ({
      sourceLineId: line.id,
      materialId: line.materialId,
      materialCode: line.materialCode,
      materialName: line.materialName,
      spec: line.spec,
      unitName: line.unitName,
      orderQty: Number(line.qty),
      receivedQty: Number(line.receivedQty),
      qty: Number(line.qty) - Number(line.receivedQty),
      price: Number(line.price),
      locationId: undefined
    }))
}

/** 编辑草稿时来源订单可能已完成（不在可选下拉中），补一条选项用于回显 */
function ensureOrderOption(order: PurOrderVO) {
  if (!orderOptions.value.some(o => o.id === order.id)) {
    orderOptions.value.unshift(order)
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
  if (!form.sourceOrderId) return '请选择来源采购订单'
  if (!form.warehouseId) return '请选择收货仓库'
  if (!form.inboundDate) return '请选择入库日期'
  if (form.lines.length === 0) return '至少需要一行入库明细'
  for (const [i, l] of form.lines.entries()) {
    if (!l.qty || l.qty <= 0) return `第 ${i + 1} 行：本次入库数量必须大于 0`
    if (l.qty > remainingOf(l)) return `第 ${i + 1} 行：入库数量超过订单剩余可入库数量（剩余 ${remainingOf(l)}）`
    if (l.price === undefined || l.price < 0) return `第 ${i + 1} 行：单价不能为负`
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
      sourceOrderId: form.sourceOrderId!,
      warehouseId: form.warehouseId!,
      inboundDate: form.inboundDate,
      remark: form.remark,
      lines: form.lines.map(l => ({
        sourceLineId: l.sourceLineId,
        materialId: l.materialId,
        qty: l.qty!,
        price: l.price!,
        locationId: l.locationId
      }))
    }
    if (form.id) {
      await updatePurInbound(payload)
      ElMessage.success('修改成功')
    } else {
      await createPurInbound(payload)
      ElMessage.success('创建成功（草稿状态，审核后入库）')
    }
    editVisible.value = false
    await loadOrderOptions()
    load()
  } finally {
    saving.value = false
  }
}

// ==================== 详情 / 审核 / 删除 ====================

const detailVisible = ref(false)
const detail = ref<PurInboundVO | null>(null)

async function openDetail(id: string) {
  detail.value = await getPurInboundDetail(id)
  detailVisible.value = true
}

async function onAudit(row: PurInboundVO) {
  await ElMessageBox.confirm(
    `审核后将回写采购订单已入库数量，并通过库存服务增加库存、写库存台账，操作不可撤销。确认审核 ${row.inboundNo}？`,
    '审核入库确认',
    { type: 'warning' }
  )
  await auditPurInbound(row.id)
  ElMessage.success('审核成功，库存已入库')
  await loadOrderOptions()
  load()
}

async function onDelete(row: PurInboundVO) {
  await ElMessageBox.confirm(`确认删除草稿单 ${row.inboundNo}？`, '删除确认', { type: 'error' })
  await deletePurInbound(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  const [suppliers, warehouses, locations] = await Promise.all([
    listSupplierOptions(),
    listWarehouseOptions(),
    listLocationOptions()
  ])
  supplierOptions.value = suppliers
  warehouseOptions.value = warehouses
  locationOptions.value = locations
  await loadOrderOptions()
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
.totals .amount { color: #f56c6c; }
.opt-sub { display: block; color: #909399; font-size: 12px; }
.material-cell span { display: block; }
</style>
