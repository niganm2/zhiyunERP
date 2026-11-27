<template>
  <el-card shadow="never" class="page-card">
    <!-- 筛选区 -->
    <el-form :inline="true" @submit.prevent>
      <el-form-item label="采购单号">
        <el-input v-model="query.keyword" placeholder="单号模糊查询" clearable style="width: 180px" @keyup.enter="load(1)" />
      </el-form-item>
      <el-form-item label="供应商">
        <el-select v-model="query.supplierId" placeholder="全部" clearable filterable style="width: 200px">
          <el-option v-for="s in supplierOptions" :key="s.id" :label="s.supplierName" :value="s.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="(v, k) in PUR_ORDER_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
      </el-form-item>
      <el-form-item label="下单日期">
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
      <el-button type="primary" icon="Plus" @click="openEdit()">新增采购订单</el-button>
    </div>

    <!-- 列表 -->
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="orderNo" label="采购单号" width="160" fixed />
      <el-table-column prop="supplierName" label="供应商" min-width="170" show-overflow-tooltip />
      <el-table-column prop="orderDate" label="下单日期" width="110" align="center" />
      <el-table-column prop="expectDate" label="期望到货" width="110" align="center">
        <template #default="{ row }">{{ row.expectDate || '—' }}</template>
      </el-table-column>
      <el-table-column label="合计数量" width="110" align="right">
        <template #default="{ row }">{{ Number(row.totalQty).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="合计金额(元)" width="120" align="right">
        <template #default="{ row }">{{ Number(row.totalAmount).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="lineCount" label="明细行" width="80" align="center" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="PUR_ORDER_STATUS[row.status as keyof typeof PUR_ORDER_STATUS]?.type" disable-transitions>
            {{ PUR_ORDER_STATUS[row.status as keyof typeof PUR_ORDER_STATUS]?.label ?? row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="160" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDetail(row.id)">详情</el-button>
          <template v-if="row.status === 0">
            <el-button link type="primary" size="small" @click="openEdit(row.id)">编辑</el-button>
            <el-button link type="success" size="small" @click="onAudit(row)">审核</el-button>
            <el-button link type="danger" size="small" @click="onDelete(row)">删除</el-button>
          </template>
          <el-button v-if="row.status === 1 || row.status === 2" link type="warning" size="small" @click="onClose(row)">关闭</el-button>
        </template>
      </el-table-column>
      <template #empty>暂无采购订单，点击「新增采购订单」创建第一张</template>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="total"
      v-model:current-page="query.pageNo" v-model:page-size="query.pageSize"
      :page-sizes="[10, 20, 50]" @current-change="load()" @size-change="load(1)" />

    <!-- 新增 / 编辑弹窗（主从结构） -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑采购订单' : '新增采购订单'" width="960px" top="6vh" destroy-on-close>
      <el-form label-width="90px">
        <el-row :gutter="16">
          <el-col :span="9">
            <el-form-item label="供应商" required>
              <el-select v-model="form.supplierId" placeholder="选择启用状态的供应商" filterable :teleported="false" style="width: 100%" @change="onSupplierChange">
                <el-option v-for="s in supplierOptions" :key="s.id" :label="`${s.supplierCode} ${s.supplierName}`" :value="s.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="7">
            <el-form-item label="下单日期" required>
              <el-date-picker v-model="form.orderDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" @change="onOrderDateChange" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="期望到货">
              <el-date-picker v-model="form.expectDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="255" placeholder="选填，255 字以内" />
        </el-form-item>

        <!-- 明细行 -->
        <el-form-item label="采购明细" required>
          <div class="lines-wrap">
            <el-table :data="form.lines" border size="small">
              <el-table-column label="物料" min-width="230">
                <template #default="{ row }">
                  <el-select v-model="row.materialId" filterable placeholder="选择物料" :teleported="false" style="width: 100%" @change="onLineMaterialChange(row)">
                    <el-option v-for="m in materialOptions" :key="m.id" :value="m.id" :label="`${m.materialCode} ${m.materialName}`">
                      <span>{{ m.materialCode }} {{ m.materialName }}</span>
                      <span class="opt-sub">{{ m.spec }} / {{ m.unitName }}</span>
                    </el-option>
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column label="数量" width="135">
                <template #default="{ row }">
                  <el-input-number v-model="row.qty" :min="0" :precision="4" :controls="false" style="width: 100%" placeholder="> 0" />
                </template>
              </el-table-column>
              <el-table-column label="未税单价" width="135">
                <template #default="{ row }">
                  <el-input-number v-model="row.price" :min="0" :precision="4" :controls="false" style="width: 100%" />
                </template>
              </el-table-column>
              <el-table-column label="税率" width="120">
                <template #default="{ row }">
                  <el-input-number v-model="row.taxRate" :min="0" :max="1" :step="0.01" :precision="4" :controls="false" style="width: 100%" placeholder="如 0.13" />
                </template>
              </el-table-column>
              <el-table-column label="行金额" width="110" align="right">
                <template #default="{ row }">{{ lineAmount(row) }}</template>
              </el-table-column>
              <el-table-column label="" width="60" align="center">
                <template #default="{ $index }">
                  <el-button link type="danger" icon="Delete" @click="form.lines.splice($index, 1)" />
                </template>
              </el-table-column>
            </el-table>
            <div class="lines-footer">
              <el-button icon="Plus" size="small" @click="addLine">添加明细</el-button>
              <span class="price-hint">选择供应商与物料后按供应商价格自动带价，可手工修改</span>
              <span class="totals">
                合计数量：<b>{{ totalQty.toFixed(2) }}</b>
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
    <el-dialog v-model="detailVisible" :title="`采购订单详情 ${detail?.orderNo ?? ''}`" width="900px" top="6vh">
      <template v-if="detail">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="采购单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="供应商">{{ detail.supplierCode }} {{ detail.supplierName }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="PUR_ORDER_STATUS[detail.status as keyof typeof PUR_ORDER_STATUS]?.type" disable-transitions>
              {{ PUR_ORDER_STATUS[detail.status as keyof typeof PUR_ORDER_STATUS]?.label }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="下单日期">{{ detail.orderDate }}</el-descriptions-item>
          <el-descriptions-item label="期望到货">{{ detail.expectDate || '—' }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ detail.createTime }}</el-descriptions-item>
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
          <el-table-column label="税率" width="80" align="right">
            <template #default="{ row }">{{ (Number(row.taxRate) * 100).toFixed(0) }}%</template>
          </el-table-column>
          <el-table-column label="行金额" width="100" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="已入库" width="90" align="right">
            <template #default="{ row }">{{ Number(row.receivedQty).toFixed(2) }}</template>
          </el-table-column>
        </el-table>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listMaterialOptions, listSupplierOptions, matchSupplierPrice } from '@/api/platform'
import type { MaterialOptionVO, SupplierOptionVO } from '@/api/platform'
import {
  PUR_ORDER_STATUS, pagePurOrder, getPurOrderDetail, createPurOrder,
  updatePurOrder, auditPurOrder, closePurOrder, deletePurOrder
} from '@/api/trade'
import type { PurOrderVO } from '@/api/trade'

/** 可编辑明细行（金额不存，展示时现算，提交时后端重算） */
interface EditableLine {
  materialId?: string
  qty?: number
  price?: number
  taxRate?: number
}

const loading = ref(false)
const rows = ref<PurOrderVO[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({ keyword: '', supplierId: undefined as string | undefined, status: undefined as number | undefined, pageNo: 1, pageSize: 10 })

const supplierOptions = ref<SupplierOptionVO[]>([])
const materialOptions = ref<MaterialOptionVO[]>([])

async function load(pageNo?: number) {
  if (pageNo) query.pageNo = pageNo
  loading.value = true
  try {
    const res = await pagePurOrder({
      keyword: query.keyword || undefined,
      supplierId: query.supplierId,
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
  query.status = undefined
  dateRange.value = null
  load(1)
}

// ==================== 新增 / 编辑 ====================

const editVisible = ref(false)
const saving = ref(false)
const form = reactive<{ id?: string; supplierId?: string; orderDate: string; expectDate: string | null; remark: string; lines: EditableLine[] }>({
  id: undefined, supplierId: undefined, orderDate: '', expectDate: null, remark: '', lines: []
})

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function addLine() {
  form.lines.push({ materialId: undefined, qty: undefined, price: undefined, taxRate: 0.13 })
}

/**
 * 按供应商价格给明细行带价：取下单日期内该供应商对该物料的最新生效价。
 * 查不到价格时清空单价，提示人工填写；查到则覆盖单价与税率（手工可再改）。
 */
async function applyLinePrice(row: EditableLine) {
  if (!form.supplierId || !row.materialId) return
  const hit = await matchSupplierPrice({
    supplierId: form.supplierId,
    materialId: row.materialId,
    date: form.orderDate || undefined
  })
  if (hit) {
    row.price = Number(hit.price)
    row.taxRate = Number(hit.taxRate)
  } else {
    row.price = undefined
    ElMessage.info('该供应商在此物料上没有有效价格，请手工填写单价')
  }
}

/** 明细行选物料后自动带价 */
async function onLineMaterialChange(row: EditableLine) {
  row.price = undefined
  await applyLinePrice(row)
}

/** 换供应商后所有已选物料的行重新带价（不同供应商价格不同） */
async function onSupplierChange() {
  for (const line of form.lines) {
    if (line.materialId) {
      await applyLinePrice(line)
    }
  }
}

/** 改下单日期后所有已选物料的行重新带价（价格按生效日期匹配） */
async function onOrderDateChange() {
  await onSupplierChange()
}

function lineAmount(row: EditableLine) {
  return (Number(row.qty || 0) * Number(row.price || 0)).toFixed(2)
}

const totalQty = computed(() => form.lines.reduce((s, l) => s + Number(l.qty || 0), 0))
const totalAmount = computed(() => form.lines.reduce((s, l) => s + Number(l.qty || 0) * Number(l.price || 0), 0))

/** 打开弹窗：无 id 为新增（默认两行空明细），有 id 为编辑（拉详情回填） */
async function openEdit(id?: string) {
  if (materialOptions.value.length === 0) {
    materialOptions.value = await listMaterialOptions()
  }
  form.id = undefined
  form.supplierId = undefined
  form.orderDate = today()
  form.expectDate = null
  form.remark = ''
  form.lines = []
  if (id) {
    const d = await getPurOrderDetail(id)
    form.id = d.id
    form.supplierId = d.supplierId
    form.orderDate = d.orderDate
    form.expectDate = d.expectDate
    form.remark = d.remark
    form.lines = (d.lines ?? []).map(l => ({ materialId: l.materialId, qty: l.qty, price: l.price, taxRate: l.taxRate }))
  } else {
    addLine()
  }
  editVisible.value = true
}

/** 前端校验：与后端规则对齐，提前拦截明显错误 */
function validate(): string | null {
  if (!form.supplierId) return '请选择供应商'
  if (!form.orderDate) return '请选择下单日期'
  if (form.lines.length === 0) return '至少需要一行采购明细'
  const seen = new Set<string>()
  for (const [i, l] of form.lines.entries()) {
    if (!l.materialId) return `第 ${i + 1} 行：请选择物料`
    if (seen.has(l.materialId)) return `第 ${i + 1} 行：物料与前面行重复`
    seen.add(l.materialId)
    if (!l.qty || l.qty <= 0) return `第 ${i + 1} 行：数量必须大于 0`
    if (l.price === undefined || l.price < 0) return `第 ${i + 1} 行：单价不能为负`
    if (l.taxRate === undefined || l.taxRate < 0 || l.taxRate > 1) return `第 ${i + 1} 行：税率需在 0 ~ 1 之间`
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
      supplierId: form.supplierId!,
      orderDate: form.orderDate,
      expectDate: form.expectDate || null,
      remark: form.remark,
      lines: form.lines.map(l => ({ materialId: l.materialId!, qty: l.qty!, price: l.price!, taxRate: l.taxRate! }))
    }
    if (form.id) {
      await updatePurOrder(payload)
      ElMessage.success('修改成功')
    } else {
      await createPurOrder(payload)
      ElMessage.success('创建成功（草稿状态，审核后生效）')
    }
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

// ==================== 详情 / 审核 / 关闭 / 删除 ====================

const detailVisible = ref(false)
const detail = ref<PurOrderVO | null>(null)

async function openDetail(id: string) {
  detail.value = await getPurOrderDetail(id)
  detailVisible.value = true
}

async function onAudit(row: PurOrderVO) {
  await ElMessageBox.confirm(`审核后明细将锁定不可修改，确认审核 ${row.orderNo}？`, '审核确认', { type: 'warning' })
  await auditPurOrder(row.id)
  ElMessage.success('审核通过')
  load()
}

async function onClose(row: PurOrderVO) {
  await ElMessageBox.confirm(`确认关闭 ${row.orderNo}？关闭后不可再入库。`, '关闭确认', { type: 'warning' })
  await closePurOrder(row.id)
  ElMessage.success('已关闭')
  load()
}

async function onDelete(row: PurOrderVO) {
  await ElMessageBox.confirm(`确认删除草稿单 ${row.orderNo}？`, '删除确认', { type: 'error' })
  await deletePurOrder(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  supplierOptions.value = await listSupplierOptions()
  load()
})
</script>

<style scoped>
.page-card { margin: 12px; }
.toolbar { margin-bottom: 12px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.lines-wrap { width: 100%; }
.lines-footer { display: flex; justify-content: space-between; align-items: center; margin-top: 8px; }
.price-hint { color: #909399; font-size: 12px; }
.totals { color: #606266; font-size: 13px; }
.totals .amount { color: #f56c6c; }
.opt-sub { float: right; color: #909399; font-size: 12px; }
</style>
