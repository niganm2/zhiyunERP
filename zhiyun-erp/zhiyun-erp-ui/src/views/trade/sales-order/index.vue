<template>
  <el-card shadow="never" class="page-card">
    <!-- 筛选区 -->
    <el-form :inline="true" @submit.prevent>
      <el-form-item label="单号">
        <el-input v-model="query.keyword" placeholder="销售单号模糊查询" clearable style="width: 180px"
          @keyup.enter="loadPage(1)" />
      </el-form-item>
      <el-form-item label="客户">
        <el-select v-model="query.customerId" placeholder="全部" clearable filterable style="width: 200px">
          <el-option v-for="c in customerOptions" :key="c.id" :label="`${c.customerCode} ${c.customerName}`"
            :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="(v, k) in SAL_ORDER_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
      </el-form-item>
      <el-form-item label="下单日期">
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
          start-placeholder="开始" end-placeholder="结束" style="width: 240px" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="loadPage(1)">查询</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 工具栏 -->
    <div class="toolbar">
      <el-button type="primary" icon="Plus" @click="openForm()">新增销售订单</el-button>
    </div>

    <!-- 列表 -->
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="orderNo" label="销售单号" width="170" />
      <el-table-column label="客户" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">{{ row.customerCode }} {{ row.customerName }}</template>
      </el-table-column>
      <el-table-column prop="orderDate" label="下单日期" width="110" />
      <el-table-column prop="deliveryDate" label="交货日期" width="110">
        <template #default="{ row }">{{ row.deliveryDate || '-' }}</template>
      </el-table-column>
      <el-table-column label="合计数量" width="100" align="right">
        <template #default="{ row }">{{ Number(row.totalQty).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="合计金额(元)" width="120" align="right">
        <template #default="{ row }">{{ Number(row.totalAmount).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="lineCount" label="行数" width="70" align="center" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="SAL_ORDER_STATUS[row.status as keyof typeof SAL_ORDER_STATUS]?.type" disable-transitions>
            {{ SAL_ORDER_STATUS[row.status as keyof typeof SAL_ORDER_STATUS]?.label }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
          <el-button v-if="row.status === 0" link type="primary" size="small" @click="openForm(row)">编辑</el-button>
          <el-button v-if="row.status === 0" link type="success" size="small" @click="onAudit(row)">审核</el-button>
          <el-button v-if="row.status === 1 || row.status === 2" link type="warning" size="small"
            @click="onClose(row)">关闭</el-button>
          <el-button v-if="row.status === 0" link type="danger" size="small" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>暂无销售订单，点击「新增销售订单」开始</template>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="total"
      v-model:current-page="query.pageNo" v-model:page-size="query.pageSize" :page-sizes="[10, 20, 50]"
      @current-change="loadPage()" @size-change="loadPage(1)" />

    <!-- 新增 / 编辑弹窗 -->
    <el-dialog v-model="formVisible" :title="form.id ? '编辑销售订单' : '新增销售订单'" width="920px" destroy-on-close>
      <el-form label-width="90px">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="客户" required>
              <el-select v-model="form.customerId" placeholder="选择客户" filterable style="width: 100%"
                @change="onCustomerChange">
                <el-option v-for="c in customerOptions" :key="c.id" :label="`${c.customerCode} ${c.customerName}`"
                  :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="下单日期" required>
              <el-date-picker v-model="form.orderDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="交货日期">
              <el-date-picker v-model="form.deliveryDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="255" show-word-limit />
        </el-form-item>
        <!-- 信用额度提示：后端审核时才真正校验，这里只做预警 -->
        <el-alert v-if="creditWarn" type="warning" :title="creditWarn" :closable="false" class="credit-alert" />
      </el-form>

      <div class="line-toolbar">
        <span class="line-title">销售明细</span>
        <el-button size="small" icon="Plus" @click="addLine">添加明细行</el-button>
      </div>
      <el-table :data="form.lines" border size="small">
        <el-table-column label="物料" min-width="220">
          <template #default="{ row }">
            <el-select v-model="row.materialId" placeholder="选择物料" filterable style="width: 100%">
              <el-option v-for="m in materialOptions" :key="m.id"
                :label="`${m.materialCode} ${m.materialName}`" :value="m.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="数量" width="140">
          <template #default="{ row }">
            <el-input-number v-model="row.qty" :min="0.0001" :precision="4" :controls="false" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="未税单价" width="140">
          <template #default="{ row }">
            <el-input-number v-model="row.price" :min="0" :precision="4" :controls="false" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="税率" width="120">
          <template #default="{ row }">
            <el-select v-model="row.taxRate" style="width: 100%">
              <el-option label="13%" :value="0.13" />
              <el-option label="9%" :value="0.09" />
              <el-option label="6%" :value="0.06" />
              <el-option label="0%" :value="0" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="行金额(元)" width="110" align="right">
          <template #default="{ row }">{{ (Number(row.qty || 0) * Number(row.price || 0)).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="70" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" size="small" @click="form.lines.splice($index, 1)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="total-bar">
        合计数量：<b>{{ totalQtyText }}</b>　合计金额：<b>¥ {{ totalAmountText }}</b>
      </div>

      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="销售订单详情" width="920px" destroy-on-close>
      <template v-if="detail">
        <el-descriptions :column="3" border>
          <el-descriptions-item label="销售单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="客户">{{ detail.customerCode }} {{ detail.customerName }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="SAL_ORDER_STATUS[detail.status as keyof typeof SAL_ORDER_STATUS]?.type" disable-transitions>
              {{ SAL_ORDER_STATUS[detail.status as keyof typeof SAL_ORDER_STATUS]?.label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="下单日期">{{ detail.orderDate }}</el-descriptions-item>
          <el-descriptions-item label="交货日期">{{ detail.deliveryDate || '-' }}</el-descriptions-item>
          <el-descriptions-item label="发货仓库">{{ detail.warehouseName || '审核时确定' }}</el-descriptions-item>
          <el-descriptions-item label="信用校验">
            {{ detail.creditCheckFlag === 1 ? '已通过' : '未校验' }}
          </el-descriptions-item>
          <el-descriptions-item label="合计数量">{{ Number(detail.totalQty).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="合计金额">¥ {{ Number(detail.totalAmount).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ detail.remark || '-' }}</el-descriptions-item>
        </el-descriptions>

        <el-table :data="detail.lines" border size="small" class="detail-lines">
          <el-table-column prop="lineNo" label="行号" width="60" align="center" />
          <el-table-column prop="materialCode" label="物料编码" width="110" />
          <el-table-column label="物料名称" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">{{ row.materialName }}<span class="opt-sub">{{ row.spec }}</span></template>
          </el-table-column>
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
          <el-table-column label="数量" width="100" align="right">
            <template #default="{ row }">{{ Number(row.qty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="已出库" width="100" align="right">
            <template #default="{ row }">{{ Number(row.shippedQty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="单价" width="100" align="right">
            <template #default="{ row }">{{ Number(row.price).toFixed(4) }}</template>
          </el-table-column>
          <el-table-column label="税率" width="80" align="center">
            <template #default="{ row }">{{ (Number(row.taxRate) * 100).toFixed(0) }}%</template>
          </el-table-column>
          <el-table-column label="行金额(元)" width="110" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
        </el-table>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 审核弹窗：选择发货仓库做库存预占 -->
    <el-dialog v-model="auditVisible" title="审核销售订单" width="480px" destroy-on-close>
      <template v-if="auditRow">
        <el-alert type="warning" :closable="false" class="audit-tip"
          :title="`审核 ${auditRow.orderNo}：将校验客户信用额度，并按发货仓库预占库存防止超卖。`" />
        <el-form label-width="90px" class="audit-form">
          <el-form-item label="发货仓库" required>
            <el-select v-model="auditWarehouseId" placeholder="选择发货仓库" style="width: 100%">
              <el-option v-for="w in warehouseOptions" :key="w.id"
                :label="`${w.warehouseCode} ${w.warehouseName}`" :value="w.id" />
            </el-select>
          </el-form-item>
        </el-form>
      </template>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="auditing" @click="onConfirmAudit">确认审核</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listCustomerOptions, listMaterialOptions, listWarehouseOptions } from '@/api/platform'
import type { CustomerOptionVO, MaterialOptionVO, WarehouseOptionVO } from '@/api/platform'
import {
  pageSalOrder, getSalOrderDetail, createSalOrder, updateSalOrder,
  auditSalOrder, closeSalOrder, deleteSalOrder, SAL_ORDER_STATUS
} from '@/api/trade'
import type { SalOrderVO, SalOrderSavePayload } from '@/api/trade'

// ==================== 列表 ====================

const loading = ref(false)
const rows = ref<SalOrderVO[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  keyword: '',
  customerId: undefined as string | undefined,
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

const customerOptions = ref<CustomerOptionVO[]>([])
const materialOptions = ref<MaterialOptionVO[]>([])
const warehouseOptions = ref<WarehouseOptionVO[]>([])

async function loadPage(pageNo?: number) {
  if (pageNo) query.pageNo = pageNo
  loading.value = true
  try {
    const res = await pageSalOrder({
      keyword: query.keyword || undefined,
      customerId: query.customerId,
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

function resetQuery() {
  query.keyword = ''
  query.customerId = undefined
  query.status = undefined
  dateRange.value = null
  loadPage(1)
}

// ==================== 新增 / 编辑 ====================

const formVisible = ref(false)
const saving = ref(false)
const form = reactive<{
  id?: string
  customerId?: string
  orderDate: string
  deliveryDate?: string
  remark: string
  lines: { materialId?: string; qty: number; price: number; taxRate: number }[]
}>({ orderDate: '', remark: '', lines: [] })

const totalQtyText = computed(() =>
  form.lines.reduce((sum, l) => sum + Number(l.qty || 0), 0).toFixed(2)
)
const totalAmountText = computed(() =>
  form.lines.reduce((sum, l) => sum + Number(l.qty || 0) * Number(l.price || 0), 0).toFixed(2)
)

/** 信用预警：合计金额超过客户额度时提示，真正的拦截在审核接口 */
const creditWarn = computed(() => {
  const customer = customerOptions.value.find(c => c.id === form.customerId)
  if (!customer || !customer.creditLimit || customer.creditLimit <= 0) return ''
  const amount = form.lines.reduce((sum, l) => sum + Number(l.qty || 0) * Number(l.price || 0), 0)
  if (amount > customer.creditLimit) {
    return `当前合计金额 ${amount.toFixed(2)} 元已超客户信用额度 ${customer.creditLimit.toFixed(2)} 元，审核将被拒绝`
  }
  return ''
})

function openForm(row?: SalOrderVO) {
  if (row) {
    getSalOrderDetail(row.id).then(detail => {
      form.id = detail.id
      form.customerId = detail.customerId
      form.orderDate = detail.orderDate
      form.deliveryDate = detail.deliveryDate ?? undefined
      form.remark = detail.remark
      form.lines = (detail.lines ?? []).map(l => ({
        materialId: l.materialId, qty: l.qty, price: l.price, taxRate: l.taxRate
      }))
      formVisible.value = true
    })
  } else {
    form.id = undefined
    form.customerId = undefined
    form.orderDate = new Date().toISOString().slice(0, 10)
    form.deliveryDate = undefined
    form.remark = ''
    form.lines = [{ materialId: undefined, qty: 1, price: 0, taxRate: 0.13 }]
    formVisible.value = true
  }
}

function addLine() {
  form.lines.push({ materialId: undefined, qty: 1, price: 0, taxRate: 0.13 })
}

function onCustomerChange() {
  // 换客户时信用预警自动按新客户额度重算（creditWarn 是 computed，无需额外处理）
}

async function onSave() {
  if (!form.customerId) return ElMessage.warning('请选择客户')
  if (!form.orderDate) return ElMessage.warning('请选择下单日期')
  if (form.lines.length === 0) return ElMessage.warning('至少需要一行明细')
  for (let i = 0; i < form.lines.length; i++) {
    const l = form.lines[i]
    if (!l.materialId) return ElMessage.warning(`第 ${i + 1} 行请选择物料`)
    if (!l.qty || l.qty <= 0) return ElMessage.warning(`第 ${i + 1} 行数量必须大于 0`)
    if (l.price == null || l.price < 0) return ElMessage.warning(`第 ${i + 1} 行单价不能为负数`)
  }

  const payload: SalOrderSavePayload = {
    id: form.id,
    customerId: form.customerId,
    orderDate: form.orderDate,
    deliveryDate: form.deliveryDate,
    remark: form.remark,
    lines: form.lines.map(l => ({
      materialId: l.materialId!,
      qty: Number(l.qty),
      price: Number(l.price),
      taxRate: Number(l.taxRate)
    }))
  }

  saving.value = true
  try {
    if (form.id) {
      await updateSalOrder(payload)
      ElMessage.success('修改成功')
    } else {
      await createSalOrder(payload)
      ElMessage.success('新增成功')
    }
    formVisible.value = false
    loadPage()
  } finally {
    saving.value = false
  }
}

// ==================== 状态操作 ====================

const auditVisible = ref(false)
const auditing = ref(false)
const auditRow = ref<SalOrderVO | null>(null)
const auditWarehouseId = ref<string>()

function onAudit(row: SalOrderVO) {
  auditRow.value = row
  auditWarehouseId.value = undefined
  auditVisible.value = true
}

async function onConfirmAudit() {
  if (!auditRow.value) return
  if (!auditWarehouseId.value) return ElMessage.warning('请选择发货仓库')
  auditing.value = true
  try {
    await auditSalOrder(auditRow.value.id, auditWarehouseId.value)
    ElMessage.success('审核成功，库存已预占')
    auditVisible.value = false
    loadPage()
  } finally {
    auditing.value = false
  }
}

async function onClose(row: SalOrderVO) {
  await ElMessageBox.confirm(
    `关闭后订单不可再出库，确认关闭 ${row.orderNo}？`,
    '关闭确认', { type: 'warning' }
  )
  await closeSalOrder(row.id)
  ElMessage.success('已关闭')
  loadPage()
}

async function onDelete(row: SalOrderVO) {
  await ElMessageBox.confirm(
    `删除后不可恢复，确认删除草稿 ${row.orderNo}？`,
    '删除确认', { type: 'warning' }
  )
  await deleteSalOrder(row.id)
  ElMessage.success('删除成功')
  loadPage()
}

// ==================== 详情 ====================

const detailVisible = ref(false)
const detail = ref<SalOrderVO | null>(null)

async function openDetail(row: SalOrderVO) {
  detail.value = await getSalOrderDetail(row.id)
  detailVisible.value = true
}

onMounted(async () => {
  const [customers, materials, warehouses] = await Promise.all([
    listCustomerOptions(), listMaterialOptions(), listWarehouseOptions()
  ])
  customerOptions.value = customers
  materialOptions.value = materials
  warehouseOptions.value = warehouses
  loadPage()
})
</script>

<style scoped>
.page-card { margin: 12px; }
.toolbar { margin-bottom: 12px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.line-toolbar { display: flex; justify-content: space-between; align-items: center; margin: 8px 0; }
.line-title { font-weight: 600; }
.total-bar { margin-top: 10px; text-align: right; color: #606266; }
.detail-lines { margin-top: 12px; }
.opt-sub { display: block; color: #909399; font-size: 12px; }
.credit-alert { margin-bottom: 8px; }
.audit-tip { margin-bottom: 14px; }
.audit-form { margin-top: 4px; }
</style>
