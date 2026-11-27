<template>
  <el-card shadow="never" class="page-card">
    <!-- 筛选区 -->
    <el-form :inline="true" @submit.prevent>
      <el-form-item label="单号">
        <el-input v-model="query.keyword" placeholder="出库单号模糊查询" clearable style="width: 180px"
          @keyup.enter="loadPage(1)" />
      </el-form-item>
      <el-form-item label="客户">
        <el-select v-model="query.customerId" placeholder="全部" clearable filterable style="width: 200px">
          <el-option v-for="c in customerOptions" :key="c.id" :label="`${c.customerCode} ${c.customerName}`"
            :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="仓库">
        <el-select v-model="query.warehouseId" placeholder="全部" clearable style="width: 150px">
          <el-option v-for="w in warehouseOptions" :key="w.id" :label="w.warehouseName" :value="w.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="(v, k) in SAL_OUTBOUND_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="loadPage(1)">查询</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 工具栏 -->
    <div class="toolbar">
      <el-button type="primary" icon="Plus" @click="openPickOrder">新增出库单</el-button>
    </div>

    <!-- 列表 -->
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="outboundNo" label="出库单号" width="185" />
      <el-table-column prop="sourceDocNo" label="来源销售订单" width="165" />
      <el-table-column label="客户" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">{{ row.customerCode }} {{ row.customerName }}</template>
      </el-table-column>
      <el-table-column prop="warehouseName" label="发货仓库" width="100" />
      <el-table-column prop="outboundDate" label="出库日期" width="105" />
      <el-table-column label="数量" width="90" align="right">
        <template #default="{ row }">{{ Number(row.totalQty).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="销售金额(元)" width="115" align="right">
        <template #default="{ row }">{{ Number(row.totalAmount).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="出库成本(元)" width="115" align="right">
        <template #default="{ row }">{{ row.status === 1 ? Number(row.totalCost).toFixed(2) : '-' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="SAL_OUTBOUND_STATUS[row.status as keyof typeof SAL_OUTBOUND_STATUS]?.type" disable-transitions>
            {{ SAL_OUTBOUND_STATUS[row.status as keyof typeof SAL_OUTBOUND_STATUS]?.label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
          <el-button v-if="row.status === 0" link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="row.status === 0" link type="success" size="small" @click="onAudit(row)">审核出库</el-button>
          <el-button v-if="row.status === 0" link type="danger" size="small" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>暂无出库单，点击「新增出库单」从销售订单发货</template>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="total"
      v-model:current-page="query.pageNo" v-model:page-size="query.pageSize" :page-sizes="[10, 20, 50]"
      @current-change="loadPage()" @size-change="loadPage(1)" />

    <!-- 选单弹窗：选择已审核销售订单 + 发货仓库 -->
    <el-dialog v-model="pickVisible" title="选择销售订单" width="760px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="销售订单" required>
          <el-select v-model="pickOrderId" placeholder="只显示已审核 / 部分出库的订单" filterable style="width: 100%">
            <el-option v-for="o in pickableOrders" :key="o.id" :value="o.id"
              :label="`${o.orderNo}　${o.customerName}　合计 ¥${Number(o.totalAmount).toFixed(2)}`" />
          </el-select>
        </el-form-item>
        <el-form-item label="发货仓库" required>
          <el-select v-model="pickWarehouseId" placeholder="选择发货仓库" style="width: 100%">
            <el-option v-for="w in warehouseOptions" :key="w.id" :label="`${w.warehouseCode} ${w.warehouseName}`"
              :value="w.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false"
        title="生成草稿时会自动带出订单剩余可出库明细，可在草稿编辑中调整数量与货位后再审核出库。" />
      <template #footer>
        <el-button @click="pickVisible = false">取消</el-button>
        <el-button type="primary" :loading="picking" @click="onCreateFromOrder">生成出库草稿</el-button>
      </template>
    </el-dialog>

    <!-- 编辑弹窗 -->
    <el-dialog v-model="editVisible" title="编辑出库草稿" width="920px" destroy-on-close>
      <template v-if="editForm">
        <el-form label-width="90px">
          <el-row :gutter="12">
            <el-col :span="8">
              <el-form-item label="来源订单">
                <el-input :model-value="editForm.sourceDocNo" disabled />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="发货仓库" required>
                <el-select v-model="editForm.warehouseId" style="width: 100%" @change="onWarehouseChange">
                  <el-option v-for="w in warehouseOptions" :key="w.id"
                    :label="`${w.warehouseCode} ${w.warehouseName}`" :value="w.id" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="出库日期" required>
                <el-date-picker v-model="editForm.outboundDate" type="date" value-format="YYYY-MM-DD"
                  style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="备注">
            <el-input v-model="editForm.remark" maxlength="255" show-word-limit />
          </el-form-item>
        </el-form>

        <el-table :data="editForm.lines" border size="small">
          <el-table-column prop="lineNo" label="行号" width="55" align="center" />
          <el-table-column label="物料" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ row.materialCode }} {{ row.materialName }}</template>
          </el-table-column>
          <el-table-column label="订单数量" width="95" align="right">
            <template #default="{ row }">{{ Number(row.orderQty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="已出库" width="95" align="right">
            <template #default="{ row }">{{ Number(row.shippedQty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="本次出库" width="150">
            <template #default="{ row }">
              <el-input-number v-model="row.qty" :min="0.0001" :max="row.remaining" :precision="4"
                :controls="false" style="width: 100%" />
            </template>
          </el-table-column>
          <el-table-column label="单价" width="90" align="right">
            <template #default="{ row }">{{ Number(row.price).toFixed(4) }}</template>
          </el-table-column>
          <el-table-column label="货位" width="160">
            <template #default="{ row }">
              <el-select v-model="row.locationId" placeholder="不指定" clearable style="width: 100%">
                <el-option v-for="loc in filteredLocations" :key="loc.id"
                  :label="`${loc.locationCode} ${loc.locationName}`" :value="loc.id" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="金额(元)" width="100" align="right">
            <template #default="{ row }">{{ (Number(row.qty || 0) * Number(row.price || 0)).toFixed(2) }}</template>
          </el-table-column>
        </el-table>

        <div class="total-bar">
          合计数量：<b>{{ editTotalQty }}</b>　合计金额：<b>¥ {{ editTotalAmount }}</b>
        </div>
      </template>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSaveEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="出库单详情" width="920px" destroy-on-close>
      <template v-if="detail">
        <el-descriptions :column="3" border>
          <el-descriptions-item label="出库单号">{{ detail.outboundNo }}</el-descriptions-item>
          <el-descriptions-item label="来源订单">{{ detail.sourceDocNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="SAL_OUTBOUND_STATUS[detail.status as keyof typeof SAL_OUTBOUND_STATUS]?.type"
              disable-transitions>
              {{ SAL_OUTBOUND_STATUS[detail.status as keyof typeof SAL_OUTBOUND_STATUS]?.label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="客户">{{ detail.customerCode }} {{ detail.customerName }}</el-descriptions-item>
          <el-descriptions-item label="发货仓库">{{ detail.warehouseName }}</el-descriptions-item>
          <el-descriptions-item label="出库日期">{{ detail.outboundDate }}</el-descriptions-item>
          <el-descriptions-item label="合计数量">{{ Number(detail.totalQty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="销售金额">¥ {{ Number(detail.totalAmount).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="出库成本">
            {{ detail.status === 1 ? '¥ ' + Number(detail.totalCost).toFixed(2) : '审核后计算' }}
          </el-descriptions-item>
        </el-descriptions>

        <el-table :data="detail.lines" border size="small" class="detail-lines">
          <el-table-column prop="lineNo" label="行号" width="55" align="center" />
          <el-table-column prop="materialCode" label="物料编码" width="105" />
          <el-table-column label="物料名称" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ row.materialName }}<span class="opt-sub">{{ row.spec }}</span></template>
          </el-table-column>
          <el-table-column prop="unitName" label="单位" width="65" align="center" />
          <el-table-column label="数量" width="90" align="right">
            <template #default="{ row }">{{ Number(row.qty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="单价" width="90" align="right">
            <template #default="{ row }">{{ Number(row.price).toFixed(4) }}</template>
          </el-table-column>
          <el-table-column label="成本单价" width="90" align="right">
            <template #default="{ row }">{{ detail.status === 1 ? Number(row.costPrice).toFixed(4) : '-' }}</template>
          </el-table-column>
          <el-table-column label="金额(元)" width="100" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="货位" width="120">
            <template #default="{ row }">{{ row.locationCode || '-' }}</template>
          </el-table-column>
        </el-table>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listCustomerOptions, listWarehouseOptions, listLocationOptions } from '@/api/platform'
import type { CustomerOptionVO, WarehouseOptionVO, LocationOptionVO } from '@/api/platform'
import {
  pageSalOutbound, getSalOutboundDetail, createSalOutboundFromOrder,
  updateSalOutbound, auditSalOutbound, deleteSalOutbound,
  pageSalOrder, getSalOrderDetail, SAL_OUTBOUND_STATUS
} from '@/api/trade'
import type { SalOutboundVO, SalOrderVO } from '@/api/trade'

// ==================== 列表 ====================

const loading = ref(false)
const rows = ref<SalOutboundVO[]>([])
const total = ref(0)
const query = reactive({
  keyword: '',
  customerId: undefined as string | undefined,
  warehouseId: undefined as string | undefined,
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

const customerOptions = ref<CustomerOptionVO[]>([])
const warehouseOptions = ref<WarehouseOptionVO[]>([])
const locationOptions = ref<LocationOptionVO[]>([])

async function loadPage(pageNo?: number) {
  if (pageNo) query.pageNo = pageNo
  loading.value = true
  try {
    const res = await pageSalOutbound({
      keyword: query.keyword || undefined,
      customerId: query.customerId,
      warehouseId: query.warehouseId,
      status: query.status,
      pageNo: query.pageNo,
      pageSize: query.pageSize
    })
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.keyword = ''
  query.customerId = undefined
  query.warehouseId = undefined
  query.status = undefined
  loadPage(1)
}

// ==================== 选单生成 ====================

const pickVisible = ref(false)
const picking = ref(false)
const pickOrderId = ref<string>()
const pickWarehouseId = ref<string>()
const pickableOrders = ref<SalOrderVO[]>([])

async function openPickOrder() {
  pickOrderId.value = undefined
  pickWarehouseId.value = undefined
  // 分别拉已审核(1)与部分出库(2)的订单，合并后按单号倒序
  const [audited, partial] = await Promise.all([
    pageSalOrder({ status: 1, pageNo: 1, pageSize: 100 }),
    pageSalOrder({ status: 2, pageNo: 1, pageSize: 100 })
  ])
  pickableOrders.value = [...audited.records, ...partial.records]
    .sort((a, b) => b.orderNo.localeCompare(a.orderNo))
  pickVisible.value = true
}

async function onCreateFromOrder() {
  if (!pickOrderId.value) return ElMessage.warning('请选择销售订单')
  if (!pickWarehouseId.value) return ElMessage.warning('请选择发货仓库')
  picking.value = true
  try {
    await createSalOutboundFromOrder(pickOrderId.value, pickWarehouseId.value)
    ElMessage.success('出库草稿已生成，可编辑后审核出库')
    pickVisible.value = false
    loadPage(1)
  } finally {
    picking.value = false
  }
}

// ==================== 编辑草稿 ====================

const editVisible = ref(false)
const saving = ref(false)
interface EditLine {
  sourceLineId: string
  materialId: string
  materialCode: string
  materialName: string
  qty: number
  price: number
  locationId?: string
  orderQty: number
  shippedQty: number
  remaining: number
  lineNo: number
}
const editForm = ref<{
  id: string
  sourceOrderId: string
  sourceDocNo: string
  warehouseId: string
  outboundDate: string
  remark: string
  lines: EditLine[]
} | null>(null)

const filteredLocations = computed(() =>
  locationOptions.value.filter(l => l.warehouseId === editForm.value?.warehouseId)
)

const editTotalQty = computed(() =>
  (editForm.value?.lines ?? []).reduce((s, l) => s + Number(l.qty || 0), 0).toFixed(2)
)
const editTotalAmount = computed(() =>
  (editForm.value?.lines ?? []).reduce((s, l) => s + Number(l.qty || 0) * Number(l.price || 0), 0).toFixed(2)
)

async function openEdit(row: SalOutboundVO) {
  const detail = await getSalOutboundDetail(row.id)
  if (!detail.sourceOrderId) {
    return ElMessage.error('未找到来源销售订单，无法编辑')
  }
  // 订单行剩余 = 订单数量 - 已出库数量，作为本次出库上限
  const order = await getSalOrderDetail(detail.sourceOrderId)
  const orderLineMap = new Map((order.lines ?? []).map(l => [l.id, l]))

  editForm.value = {
    id: detail.id,
    sourceOrderId: detail.sourceOrderId,
    sourceDocNo: detail.sourceDocNo,
    warehouseId: detail.warehouseId,
    outboundDate: detail.outboundDate,
    remark: detail.remark,
    lines: (detail.lines ?? []).map(l => {
      const ol = orderLineMap.get(l.sourceLineId)
      const remaining = ol ? Number(ol.qty) - Number(ol.shippedQty) : Number(l.qty)
      return {
        sourceLineId: l.sourceLineId,
        materialId: l.materialId,
        materialCode: l.materialCode,
        materialName: l.materialName,
        qty: l.qty,
        price: l.price,
        locationId: l.locationId && l.locationId !== '0' ? l.locationId : undefined,
        orderQty: ol ? Number(ol.qty) : Number(l.qty),
        shippedQty: ol ? Number(ol.shippedQty) : 0,
        remaining,
        lineNo: l.lineNo
      }
    })
  }
  editVisible.value = true
}

function onWarehouseChange() {
  // 换仓库后清空不在新仓库下的货位选择
  const valid = new Set(filteredLocations.value.map(l => l.id))
  editForm.value?.lines.forEach(l => {
    if (l.locationId && !valid.has(l.locationId)) l.locationId = undefined
  })
}

async function onSaveEdit() {
  const f = editForm.value
  if (!f) return
  for (const l of f.lines) {
    if (!l.qty || l.qty <= 0) return ElMessage.warning(`第 ${l.lineNo} 行出库数量必须大于 0`)
    if (l.qty > l.remaining) return ElMessage.warning(`第 ${l.lineNo} 行出库数量不能超过剩余可出库数量`)
  }
  saving.value = true
  try {
    await updateSalOutbound({
      id: f.id,
      sourceOrderId: f.sourceOrderId,
      warehouseId: f.warehouseId,
      outboundDate: f.outboundDate,
      remark: f.remark,
      lines: f.lines.map(l => ({
        sourceLineId: l.sourceLineId,
        materialId: l.materialId,
        qty: Number(l.qty),
        price: Number(l.price),
        locationId: l.locationId
      }))
    })
    ElMessage.success('保存成功')
    editVisible.value = false
    loadPage()
  } finally {
    saving.value = false
  }
}

// ==================== 状态操作 ====================

async function onAudit(row: SalOutboundVO) {
  await ElMessageBox.confirm(
    `审核后不可撤销：将扣减库存、写入台账并回写订单已出库数量，确认审核出库 ${row.outboundNo}？`,
    '审核出库确认', { type: 'warning' }
  )
  await auditSalOutbound(row.id)
  ElMessage.success('出库成功')
  loadPage()
}

async function onDelete(row: SalOutboundVO) {
  await ElMessageBox.confirm(
    `删除后不可恢复，确认删除草稿 ${row.outboundNo}？`,
    '删除确认', { type: 'warning' }
  )
  await deleteSalOutbound(row.id)
  ElMessage.success('删除成功')
  loadPage()
}

// ==================== 详情 ====================

const detailVisible = ref(false)
const detail = ref<SalOutboundVO | null>(null)

async function openDetail(row: SalOutboundVO) {
  detail.value = await getSalOutboundDetail(row.id)
  detailVisible.value = true
}

onMounted(async () => {
  const [customers, warehouses, locations] = await Promise.all([
    listCustomerOptions(), listWarehouseOptions(), listLocationOptions()
  ])
  customerOptions.value = customers
  warehouseOptions.value = warehouses
  locationOptions.value = locations
  loadPage()
})
</script>

<style scoped>
.page-card { margin: 12px; }
.toolbar { margin-bottom: 12px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.total-bar { margin-top: 10px; text-align: right; color: #606266; }
.detail-lines { margin-top: 12px; }
.opt-sub { display: block; color: #909399; font-size: 12px; }
</style>
