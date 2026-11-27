<template>
  <div class="mrp-page">
    <!-- 运算参数 -->
    <el-card shadow="never" class="page-card">
      <template #header>
        <div class="card-header">
          <span>MRP 运算参数</span>
          <span class="tip">需求来源：已审核 / 部分出库销售订单的未发货数量</span>
        </div>
      </template>
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="运算日期">
          <el-date-picker v-model="form.planDate" type="date" value-format="YYYY-MM-DD" style="width: 150px" />
        </el-form-item>
        <el-form-item label="需求截止日期">
          <el-date-picker v-model="form.dateTo" type="date" value-format="YYYY-MM-DD" clearable
            placeholder="不限" style="width: 150px" />
        </el-form-item>
        <el-form-item label="扣减库存">
          <el-switch v-model="form.useStock" />
        </el-form-item>
        <el-form-item label="扣减预占">
          <el-switch v-model="form.useReserved" :disabled="!form.useStock" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Cpu" :loading="running" @click="onRun">执行运算</el-button>
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" show-icon
        title="运算口径：有启用 BOM 的物料生成生产建议，并按「单位用量 × (1 + 损耗率)」逐层展开子件；无 BOM 的物料生成采购建议。库存按物料跨仓库汇总，逐笔需求依次冲抵。运算结果按批次落表，可在「MRP 历史」查询；转单后回写标记，避免重复转单。" />
    </el-card>

    <!-- 运算结果 -->
    <el-card v-if="result" shadow="never" class="page-card">
      <template #header>
        <div class="card-header">
          <span>运算结果（{{ result.planDate }} · {{ result.runNo }}）</span>
          <div class="summary">
            <el-tag type="info" disable-transitions>需求订单 {{ result.demandOrderCount }} 张</el-tag>
            <el-tag type="info" disable-transitions>需求行 {{ result.demandCount }}</el-tag>
            <el-tag type="warning" disable-transitions>生产建议 {{ result.produceCount }}</el-tag>
            <el-tag type="primary" disable-transitions>采购建议 {{ result.purchaseCount }}</el-tag>
          </div>
        </div>
      </template>

      <div class="batch-bar">
        <span class="tip">已选 {{ selectedRows.length }} 条（已转单建议不可勾选）</span>
        <div class="batch-actions">
          <el-button type="warning" :disabled="!selectedRows.length" @click="openBatchWorkOrder">
            批量转生产工单
          </el-button>
          <el-button type="primary" :disabled="!selectedRows.length" @click="openBatchPurchase">
            批量转采购单
          </el-button>
          <el-button type="success" :disabled="!selectedRows.length" @click="openSupplierBatch">
            按供应商分组转单
          </el-button>
        </div>
      </div>

      <el-table ref="tableRef" :data="result.suggestions" border stripe @selection-change="onSelectionChange">
        <el-table-column type="selection" width="45" align="center" :selectable="canSelect" />
        <el-table-column label="层级" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.level === 0" type="info" size="small" disable-transitions>独立需求</el-tag>
            <span v-else>L{{ row.level }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="materialCode" label="物料编码" width="120" />
        <el-table-column label="物料名称" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <span>{{ row.materialName }}</span>
            <span class="opt-sub">{{ row.spec }} / {{ row.unitName }}</span>
          </template>
        </el-table-column>
        <el-table-column label="毛需求" width="105" align="right">
          <template #default="{ row }">{{ fmt(row.demandQty) }}</template>
        </el-table-column>
        <el-table-column label="现有库存" width="105" align="right">
          <template #default="{ row }">{{ fmt(row.stockQty) }}</template>
        </el-table-column>
        <el-table-column label="已预占" width="95" align="right">
          <template #default="{ row }">{{ fmt(row.reservedQty) }}</template>
        </el-table-column>
        <el-table-column label="可用量" width="95" align="right">
          <template #default="{ row }">{{ fmt(row.availableQty) }}</template>
        </el-table-column>
        <el-table-column label="建议类型" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.suggestType === 2 ? 'warning' : 'primary'" disable-transitions>
              {{ row.suggestType === 2 ? '生产' : '采购' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="建议数量" width="115" align="right">
          <template #default="{ row }">
            <b :class="row.suggestType === 2 ? 'produce-text' : 'purchase-text'">{{ fmt(row.suggestQty) }}</b>
          </template>
        </el-table-column>
        <el-table-column label="建议供应商" width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <template v-if="row.suggestType === 1">
              <template v-if="row.supplierId && row.supplierId !== '0'">
                <span>{{ row.supplierName }}</span>
                <span class="opt-sub">{{ fmt(row.suggestPrice) }} · {{ fmtPercent(row.taxRate) }}</span>
              </template>
              <template v-else>
                <el-tag type="danger" size="small" disable-transitions>未匹配</el-tag>
                <span class="opt-sub">未维护供应商价格</span>
              </template>
            </template>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column prop="bomCode" label="BOM 编码" width="130">
          <template #default="{ row }">{{ row.bomCode || '—' }}</template>
        </el-table-column>
        <el-table-column prop="source" label="需求来源" min-width="170" show-overflow-tooltip />
        <el-table-column label="转单状态" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="row.convertStatus === 1 ? 'success' : 'info'" size="small" disable-transitions>
              {{ row.convertStatus === 1 ? '已转单' : '未转单' }}
            </el-tag>
            <span v-if="row.convertStatus === 1 && row.convertDocNo" class="opt-sub">{{ row.convertDocNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right" align="center">
          <template #default="{ row }">
            <el-button v-if="row.suggestType === 2" link type="primary" size="small"
              :disabled="row.convertStatus === 1" @click="openConvert(row)">
              转生产工单
            </el-button>
            <el-button v-else link type="primary" size="small"
              :disabled="row.convertStatus === 1" @click="openPurchase(row)">
              转采购单
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="毛需求已被库存完全覆盖，无需补货或生产" :image-size="70" />
        </template>
      </el-table>
    </el-card>

    <!-- 未运算时的引导 -->
    <el-card v-else shadow="never" class="page-card">
      <el-empty description="设置运算参数后点击「执行运算」，系统将按销售需求 + BOM + 库存可用量生成建议" />
    </el-card>

    <!-- 生产建议转工单 -->
    <el-dialog v-model="convertVisible" title="生产建议转生产工单" width="620px" destroy-on-close>
      <template v-if="current">
        <el-descriptions :column="2" border size="small" style="margin-bottom: 14px">
          <el-descriptions-item label="产出物料">{{ current.materialCode }} {{ current.materialName }}</el-descriptions-item>
          <el-descriptions-item label="规格 / 单位">{{ current.spec || '—' }} / {{ current.unitName }}</el-descriptions-item>
          <el-descriptions-item label="建议数量">{{ fmt(current.suggestQty) }}</el-descriptions-item>
          <el-descriptions-item label="BOM">{{ current.bomCode }}</el-descriptions-item>
        </el-descriptions>
        <el-form label-width="90px">
          <el-form-item label="计划数量" required>
            <el-input-number v-model="convertForm.qty" :min="0" :precision="4" :controls="false" style="width: 100%" />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="计划开工" required>
                <el-date-picker v-model="convertForm.planStart" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="计划完工" required>
                <el-date-picker v-model="convertForm.planEnd" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="备注">
            <el-input v-model="convertForm.remark" maxlength="255" placeholder="选填，255 字以内" />
          </el-form-item>
        </el-form>
        <el-alert type="info" :closable="false" show-icon
          title="工单用料由后端按该物料启用 BOM 自动展开（单位用量 × (1 + 损耗率)），生成的工单为草稿状态。" />
      </template>
      <template #footer>
        <el-button @click="convertVisible = false">取消</el-button>
        <el-button type="primary" :loading="converting" @click="onConvert">生成工单</el-button>
      </template>
    </el-dialog>

    <!-- 采购建议转采购订单 -->
    <el-dialog v-model="purchaseVisible" title="采购建议转采购订单" width="620px" destroy-on-close>
      <template v-if="current">
        <el-descriptions :column="2" border size="small" style="margin-bottom: 14px">
          <el-descriptions-item label="采购物料">{{ current.materialCode }} {{ current.materialName }}</el-descriptions-item>
          <el-descriptions-item label="规格 / 单位">{{ current.spec || '—' }} / {{ current.unitName }}</el-descriptions-item>
          <el-descriptions-item label="建议数量">{{ fmt(current.suggestQty) }}</el-descriptions-item>
          <el-descriptions-item label="需求来源">{{ current.source || '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-form label-width="100px">
          <el-form-item label="供应商" required>
            <el-select v-model="purchaseForm.supplierId" filterable placeholder="请选择供应商" style="width: 100%"
              :loading="supplierLoading">
              <el-option v-for="s in suppliers" :key="s.id" :label="`${s.supplierCode} ${s.supplierName}`" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="下单日期" required>
                <el-date-picker v-model="purchaseForm.orderDate" type="date" value-format="YYYY-MM-DD"
                  style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="期望到货">
                <el-date-picker v-model="purchaseForm.expectDate" type="date" value-format="YYYY-MM-DD" clearable
                  placeholder="选填" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="采购数量" required>
                <el-input-number v-model="purchaseForm.qty" :min="0" :precision="4" :controls="false"
                  style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="含税单价" required>
                <el-input-number v-model="purchaseForm.price" :min="0" :precision="4" :controls="false"
                  style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="税率" required>
            <el-input-number v-model="purchaseForm.taxRate" :min="0" :max="1" :step="0.01" :precision="2"
              style="width: 100%" />
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="purchaseForm.remark" maxlength="255" placeholder="选填，255 字以内" />
          </el-form-item>
        </el-form>
        <el-alert type="info" :closable="false" show-icon
          title="生成的采购订单为草稿状态，金额由后端按「数量 × 单价」计算；一张建议生成一张独立采购订单，可在「采购订单」中合并或审核。" />
      </template>
      <template #footer>
        <el-button @click="purchaseVisible = false">取消</el-button>
        <el-button type="primary" :loading="purchasing" @click="onPurchase">生成采购订单</el-button>
      </template>
    </el-dialog>

    <!-- 批量转生产工单 -->
    <el-dialog v-model="batchWoVisible" title="批量转生产工单" width="700px" destroy-on-close>
      <el-alert type="info" :closable="false" show-icon style="margin-bottom: 12px"
        :title="`已选 ${batchWoRows.length} 条生产建议，每条建议生成一张独立工单（数量取建议数量），允许部分成功。`" />
      <el-table :data="batchWoRows" border stripe size="small" max-height="240">
        <el-table-column prop="materialCode" label="产出物料" width="120" />
        <el-table-column label="物料名称" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <span>{{ row.materialName }}</span>
            <span class="opt-sub">{{ row.spec }} / {{ row.unitName }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="bomCode" label="BOM 编码" width="130" />
        <el-table-column label="建议数量" width="110" align="right">
          <template #default="{ row }">{{ fmt(row.suggestQty) }}</template>
        </el-table-column>
      </el-table>
      <el-form label-width="90px" style="margin-top: 14px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="计划开工" required>
              <el-date-picker v-model="batchWoForm.planStart" type="date" value-format="YYYY-MM-DD"
                style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计划完工" required>
              <el-date-picker v-model="batchWoForm.planEnd" type="date" value-format="YYYY-MM-DD"
                style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="batchWoForm.remark" maxlength="255" placeholder="选填，255 字以内" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="batchWoVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchWoLoading" @click="onBatchWorkOrder">
          生成 {{ batchWoRows.length }} 张工单
        </el-button>
      </template>
    </el-dialog>

    <!-- 批量转采购订单 -->
    <el-dialog v-model="batchPoVisible" title="批量转采购订单" width="920px" destroy-on-close>
      <el-form label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="供应商" required>
              <el-select v-model="batchPoForm.supplierId" filterable placeholder="请选择供应商" style="width: 100%"
                :loading="supplierLoading">
                <el-option v-for="s in suppliers" :key="s.id" :label="`${s.supplierCode} ${s.supplierName}`"
                  :value="s.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="下单日期" required>
              <el-date-picker v-model="batchPoForm.orderDate" type="date" value-format="YYYY-MM-DD"
                style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="期望到货">
              <el-date-picker v-model="batchPoForm.expectDate" type="date" value-format="YYYY-MM-DD" clearable
                placeholder="选填" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="备注">
              <el-input v-model="batchPoForm.remark" maxlength="255" placeholder="选填，255 字以内" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <el-table :data="batchPoRows" border stripe size="small" max-height="320">
        <el-table-column prop="materialCode" label="物料编码" width="120" />
        <el-table-column label="物料名称" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <span>{{ row.materialName }}</span>
            <span class="opt-sub">{{ row.spec }} / {{ row.unitName }}</span>
          </template>
        </el-table-column>
        <el-table-column label="建议数量" width="100" align="right">
          <template #default="{ row }">{{ fmt(row.suggestQty) }}</template>
        </el-table-column>
        <el-table-column label="采购数量" width="140">
          <template #default="{ row }">
            <el-input-number v-model="row.qty" :min="0.0001" :precision="4" :controls="false"
              style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="未税单价" width="140">
          <template #default="{ row }">
            <el-input-number v-model="row.price" :min="0" :precision="4" :controls="false" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="税率" width="120">
          <template #default="{ row }">
            <el-input-number v-model="row.taxRate" :min="0" :max="1" :step="0.01" :precision="2"
              :controls="false" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="行金额" width="110" align="right">
          <template #default="{ row }">{{ fmt((row.qty || 0) * (row.price || 0)) }}</template>
        </el-table-column>
      </el-table>

      <el-alert type="info" :closable="false" show-icon style="margin-top: 12px"
        :title="`已选 ${batchPoRows.length} 条采购建议，合并生成一张采购订单（多明细行）；任一条建议已转单或建单失败，整批回滚。`" />
      <template #footer>
        <el-button @click="batchPoVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchPoLoading" :disabled="!batchPoRows.length"
          @click="onBatchPurchase">
          生成采购订单
        </el-button>
      </template>
    </el-dialog>

    <!-- 按供应商分组转采购单 -->
    <el-dialog v-model="supplierBatchVisible" title="按供应商分组转采购单" width="980px" destroy-on-close>
      <el-form label-width="90px">
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="下单日期" required>
              <el-date-picker v-model="supplierBatchForm.orderDate" type="date" value-format="YYYY-MM-DD"
                style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="期望到货">
              <el-date-picker v-model="supplierBatchForm.expectDate" type="date" value-format="YYYY-MM-DD"
                clearable placeholder="选填" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="备注">
              <el-input v-model="supplierBatchForm.remark" maxlength="255" placeholder="选填，255 字以内" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div v-for="group in supplierBatchGroups" :key="group.supplierId" class="supplier-group">
        <div class="group-header">
          <div>
            <el-tag :type="group.supplierId === '0' ? 'danger' : 'success'" disable-transitions>
              {{ group.supplierName || '未匹配供应商' }}
            </el-tag>
            <span class="tip" style="margin-left: 8px">
              {{ group.rows.length }} 条建议 · 预计金额 {{ fmt(group.amount) }}
            </span>
          </div>
          <span v-if="group.supplierId === '0'" class="tip">未维护该物料的供应商价格，本组将转单失败</span>
        </div>
        <el-table :data="group.rows" border stripe size="small">
          <el-table-column prop="materialCode" label="物料编码" width="120" />
          <el-table-column label="物料名称" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <span>{{ row.materialName }}</span>
              <span class="opt-sub">{{ row.spec }} / {{ row.unitName }}</span>
            </template>
          </el-table-column>
          <el-table-column label="建议数量" width="110" align="right">
            <template #default="{ row }">{{ fmt(row.suggestQty) }}</template>
          </el-table-column>
          <el-table-column label="未税单价" width="110" align="right">
            <template #default="{ row }">{{ fmt(row.suggestPrice) }}</template>
          </el-table-column>
          <el-table-column label="税率" width="90" align="right">
            <template #default="{ row }">{{ fmtPercent(row.taxRate) }}</template>
          </el-table-column>
          <el-table-column label="行金额" width="120" align="right">
            <template #default="{ row }">{{ fmt(row.suggestQty * row.suggestPrice) }}</template>
          </el-table-column>
        </el-table>
      </div>

      <el-alert type="info" :closable="false" show-icon style="margin-top: 12px"
        :title="`已选 ${supplierBatchRows.length} 条采购建议，按默认供应商分为 ${supplierBatchGroups.length} 组，每组生成一张采购订单；每个供应商独立事务，允许部分成功。单价与税率取 MRP 运算时的供应商价格。`" />
      <template #footer>
        <el-button @click="supplierBatchVisible = false">取消</el-button>
        <el-button type="primary" :loading="supplierBatchLoading" :disabled="!supplierBatchRows.length"
          @click="onSupplierBatch">
          生成 {{ supplierBatchGroups.filter(group => group.supplierId !== '0').length }} 张采购订单
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  runMrp,
  mrpToWorkOrder,
  markMrpConverted,
  mrpBatchToWorkOrder,
  mrpBatchToPurchaseOrder,
  mrpBatchToPurchaseOrderBySupplier
} from '@/api/production'
import type {
  MrpBatchItemVO,
  MrpBatchResultVO,
  MrpResultVO,
  MrpSuggestionVO,
  MrpSupplierBatchResultVO
} from '@/api/production'
import { createPurOrder, getPurOrderDetail } from '@/api/trade'
import { listSupplierOptions } from '@/api/platform'
import type { SupplierOptionVO } from '@/api/platform'

/** 运算参数 */
const form = reactive({
  planDate: today(),
  dateTo: addDays(today(), 30),
  useStock: true,
  useReserved: true
})

const running = ref(false)
const result = ref<MrpResultVO | null>(null)

/** 表格实例：运算后清空勾选 */
const tableRef = ref<{ clearSelection: () => void } | null>(null)
/** 当前勾选的建议行 */
const selectedRows = ref<MrpSuggestionVO[]>([])

/** 已转单的建议不可再勾选 */
function canSelect(row: MrpSuggestionVO) {
  return row.convertStatus !== 1
}

function onSelectionChange(rows: MrpSuggestionVO[]) {
  selectedRows.value = rows
}

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** 日期加天数，返回 yyyy-MM-dd */
function addDays(date: string, days: number) {
  const d = new Date(`${date}T00:00:00`)
  d.setDate(d.getDate() + days)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function fmt(value?: number) {
  return Number(value || 0).toFixed(2)
}

/** 税率以百分比展示，0.13 → 13% */
function fmtPercent(value?: number) {
  return `${(Number(value || 0) * 100).toFixed(2)}%`
}

async function onRun() {
  if (!form.planDate) {
    ElMessage.warning('请选择运算日期')
    return
  }
  if (form.dateTo && form.dateTo < form.planDate) {
    ElMessage.warning('需求截止日期不能早于运算日期')
    return
  }
  running.value = true
  try {
    result.value = await runMrp({
      planDate: form.planDate,
      dateTo: form.dateTo || undefined,
      useStock: form.useStock,
      useReserved: form.useReserved
    })
    // 新批次不继承上一批次的勾选
    tableRef.value?.clearSelection()
    selectedRows.value = []
    ElMessage.success(`运算完成，共 ${result.value.suggestionCount} 条建议`)
  } finally {
    running.value = false
  }
}

// ==================== 生产建议转工单 ====================

const convertVisible = ref(false)
const converting = ref(false)
const current = ref<MrpSuggestionVO | null>(null)
const convertForm = reactive({
  qty: 0,
  planStart: '',
  planEnd: '',
  remark: 'MRP 运算生成'
})

function openConvert(row: MrpSuggestionVO) {
  current.value = row
  convertForm.qty = Number(row.suggestQty)
  convertForm.planStart = form.planDate
  convertForm.planEnd = addDays(form.planDate, 7)
  convertForm.remark = 'MRP 运算生成'
  convertVisible.value = true
}

async function onConvert() {
  if (!convertForm.qty || convertForm.qty <= 0) {
    ElMessage.warning('计划数量必须大于 0')
    return
  }
  if (!convertForm.planStart || !convertForm.planEnd) {
    ElMessage.warning('请选择计划开工 / 完工日期')
    return
  }
  if (convertForm.planEnd < convertForm.planStart) {
    ElMessage.warning('计划完工日期不能早于计划开工日期')
    return
  }
  const target = current.value!
  if (target.convertStatus === 1) {
    ElMessage.warning('该建议已转单，请勿重复操作')
    return
  }
  converting.value = true
  try {
    const res = await mrpToWorkOrder({
      suggestionId: target.id,
      materialId: target.materialId,
      qty: convertForm.qty,
      planStart: convertForm.planStart,
      planEnd: convertForm.planEnd,
      remark: convertForm.remark
    })
    target.convertStatus = 1
    target.convertType = 2
    target.convertDocNo = res.woNo
    ElMessage.success(`已生成生产工单 ${res.woNo}（草稿），请到「生产工单」下达`)
    convertVisible.value = false
  } finally {
    converting.value = false
  }
}

// ==================== 采购建议转采购订单 ====================

const purchaseVisible = ref(false)
const purchasing = ref(false)
const supplierLoading = ref(false)
const suppliers = ref<SupplierOptionVO[]>([])
const purchaseForm = reactive({
  supplierId: '',
  orderDate: '',
  expectDate: '',
  qty: 0,
  price: 0,
  taxRate: 0.13,
  remark: 'MRP 运算生成'
})

/** 启用供应商只加载一次，避免每次打开弹窗重复请求 */
async function loadSuppliers() {
  if (suppliers.value.length) return
  supplierLoading.value = true
  try {
    suppliers.value = await listSupplierOptions()
  } finally {
    supplierLoading.value = false
  }
}

function openPurchase(row: MrpSuggestionVO) {
  current.value = row
  const matched = row.supplierId && row.supplierId !== '0'
  purchaseForm.supplierId = matched ? row.supplierId : ''
  purchaseForm.orderDate = form.planDate
  purchaseForm.expectDate = addDays(form.planDate, 7)
  purchaseForm.qty = Number(row.suggestQty)
  purchaseForm.price = Number(row.suggestPrice || 0)
  purchaseForm.taxRate = matched ? Number(row.taxRate) : 0.13
  purchaseForm.remark = 'MRP 运算生成'
  purchaseVisible.value = true
  loadSuppliers()
}

async function onPurchase() {
  if (!purchaseForm.supplierId) {
    ElMessage.warning('请选择供应商')
    return
  }
  if (!purchaseForm.orderDate) {
    ElMessage.warning('请选择下单日期')
    return
  }
  if (!purchaseForm.qty || purchaseForm.qty <= 0) {
    ElMessage.warning('采购数量必须大于 0')
    return
  }
  if (purchaseForm.price == null || purchaseForm.price < 0) {
    ElMessage.warning('含税单价不能为负数')
    return
  }
  if (purchaseForm.taxRate < 0 || purchaseForm.taxRate > 1) {
    ElMessage.warning('税率必须在 0~1 之间')
    return
  }
  const target = current.value!
  if (target.convertStatus === 1) {
    ElMessage.warning('该建议已转单，请勿重复操作')
    return
  }
  purchasing.value = true
  try {
    const id = await createPurOrder({
      supplierId: purchaseForm.supplierId,
      orderDate: purchaseForm.orderDate,
      expectDate: purchaseForm.expectDate || null,
      remark: purchaseForm.remark,
      lines: [
        {
          materialId: target.materialId,
          qty: purchaseForm.qty,
          price: purchaseForm.price,
          taxRate: purchaseForm.taxRate
        }
      ]
    })
    const detail = await getPurOrderDetail(id)
    // 回写转单标记，防止该建议被重复转单
    let marked = true
    try {
      await markMrpConverted(target.id, detail.orderNo)
    } catch {
      marked = false
    }
    target.convertStatus = 1
    target.convertType = 1
    target.convertDocNo = detail.orderNo
    ElMessage.success(`已生成采购订单 ${detail.orderNo}（草稿），请到「采购订单」审核`)
    if (!marked) {
      ElMessage.warning('采购订单已生成，但转单标记回写失败，请刷新后核对')
    }
    purchaseVisible.value = false
  } finally {
    purchasing.value = false
  }
}

// ==================== 批量转单 ====================

/** 批量采购弹窗的行：展示字段 + 可编辑的价格字段 */
interface BatchPoRow {
  suggestionId: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  suggestQty: number
  qty: number
  price: number
  taxRate: number
}

const batchWoVisible = ref(false)
const batchWoLoading = ref(false)
const batchWoRows = ref<MrpSuggestionVO[]>([])
const batchWoForm = reactive({
  planStart: '',
  planEnd: '',
  remark: 'MRP 批量转单生成'
})

const batchPoVisible = ref(false)
const batchPoLoading = ref(false)
const batchPoRows = ref<BatchPoRow[]>([])
const batchPoForm = reactive({
  supplierId: '',
  orderDate: '',
  expectDate: '',
  remark: 'MRP 批量转单生成'
})

/** 批量结果回写行状态：成功的建议置为已转单，并清空勾选 */
function applyBatchResult(res: MrpBatchResultVO, convertType: number) {
  const itemMap = new Map<string, MrpBatchItemVO>()
  res.items.forEach(item => itemMap.set(String(item.suggestionId), item))
  result.value?.suggestions.forEach(row => {
    const item = itemMap.get(row.id)
    if (item?.success) {
      row.convertStatus = 1
      row.convertType = convertType
      row.convertDocNo = item.docNo || res.docNo || ''
    }
  })
  tableRef.value?.clearSelection()
  selectedRows.value = []
}

/** 批量工单允许部分成功，失败原因逐条弹窗展示 */
function showBatchFailures(res: MrpBatchResultVO) {
  if (res.failCount <= 0) return
  const detail = res.items
    .filter(item => !item.success)
    .map(item => `${item.materialCode || item.suggestionId}：${item.message || '转单失败'}`)
    .join('\n')
  ElMessageBox.alert(detail, `部分建议转单失败（${res.failCount} 条）`, {
    type: 'warning',
    confirmButtonText: '知道了'
  })
}

function openBatchWorkOrder() {
  if (!selectedRows.value.length) return
  if (selectedRows.value.some(row => row.suggestType !== 2)) {
    ElMessage.warning('批量转工单只能勾选生产建议，请取消勾选采购建议')
    return
  }
  batchWoRows.value = [...selectedRows.value]
  batchWoForm.planStart = form.planDate
  batchWoForm.planEnd = addDays(form.planDate, 7)
  batchWoForm.remark = 'MRP 批量转单生成'
  batchWoVisible.value = true
}

async function onBatchWorkOrder() {
  if (!batchWoForm.planStart || !batchWoForm.planEnd) {
    ElMessage.warning('请选择计划开工 / 完工日期')
    return
  }
  if (batchWoForm.planEnd < batchWoForm.planStart) {
    ElMessage.warning('计划完工日期不能早于计划开工日期')
    return
  }
  batchWoLoading.value = true
  try {
    const res = await mrpBatchToWorkOrder({
      suggestionIds: batchWoRows.value.map(row => row.id),
      planStart: batchWoForm.planStart,
      planEnd: batchWoForm.planEnd,
      remark: batchWoForm.remark
    })
    applyBatchResult(res, 2)
    batchWoVisible.value = false
    if (res.failCount > 0) {
      ElMessage.warning(`批量转工单完成：成功 ${res.successCount} 条，失败 ${res.failCount} 条`)
      showBatchFailures(res)
    } else {
      ElMessage.success(`已生成 ${res.successCount} 张生产工单（草稿），请到「生产工单」下达`)
    }
  } finally {
    batchWoLoading.value = false
  }
}

function openBatchPurchase() {
  if (!selectedRows.value.length) return
  if (selectedRows.value.some(row => row.suggestType !== 1)) {
    ElMessage.warning('批量转采购单只能勾选采购建议，请取消勾选生产建议')
    return
  }
  batchPoRows.value = selectedRows.value.map(row => {
    const matched = row.supplierId && row.supplierId !== '0'
    return {
      suggestionId: row.id,
      materialId: row.materialId,
      materialCode: row.materialCode,
      materialName: row.materialName,
      spec: row.spec,
      unitName: row.unitName,
      suggestQty: Number(row.suggestQty),
      qty: Number(row.suggestQty),
      price: Number(row.suggestPrice || 0),
      taxRate: matched ? Number(row.taxRate) : 0.13
    }
  })
  // 勾选行建议供应商一致时自动带出，避免重复选择
  const supplierIds = new Set(
    selectedRows.value
      .map(row => row.supplierId)
      .filter(supplierId => supplierId && supplierId !== '0')
  )
  batchPoForm.supplierId = supplierIds.size === 1 ? Array.from(supplierIds)[0] : ''
  batchPoForm.orderDate = form.planDate
  batchPoForm.expectDate = addDays(form.planDate, 7)
  batchPoForm.remark = 'MRP 批量转单生成'
  batchPoVisible.value = true
  loadSuppliers()
}

async function onBatchPurchase() {
  if (!batchPoForm.supplierId) {
    ElMessage.warning('请选择供应商')
    return
  }
  if (!batchPoForm.orderDate) {
    ElMessage.warning('请选择下单日期')
    return
  }
  for (let i = 0; i < batchPoRows.value.length; i++) {
    const row = batchPoRows.value[i]
    if (!row.qty || row.qty <= 0) {
      ElMessage.warning(`第 ${i + 1} 行采购数量必须大于 0`)
      return
    }
    if (row.price == null || row.price < 0) {
      ElMessage.warning(`第 ${i + 1} 行单价不能为负数`)
      return
    }
    if (row.taxRate < 0 || row.taxRate > 1) {
      ElMessage.warning(`第 ${i + 1} 行税率必须在 0~1 之间`)
      return
    }
  }
  batchPoLoading.value = true
  try {
    const res = await mrpBatchToPurchaseOrder({
      supplierId: batchPoForm.supplierId,
      orderDate: batchPoForm.orderDate,
      expectDate: batchPoForm.expectDate || null,
      remark: batchPoForm.remark,
      lines: batchPoRows.value.map(row => ({
        suggestionId: row.suggestionId,
        materialId: row.materialId,
        qty: row.qty,
        price: row.price,
        taxRate: row.taxRate
      }))
    })
    applyBatchResult(res, 1)
    batchPoVisible.value = false
    ElMessage.success(`已生成采购订单 ${res.docNo}（草稿），共 ${res.successCount} 行明细，请到「采购订单」审核`)
  } finally {
    batchPoLoading.value = false
  }
}

// ==================== 按供应商分组转采购单 ====================

/** 前端预览用的供应商分组 */
interface SupplierBatchGroup {
  supplierId: string
  supplierName: string
  rows: MrpSuggestionVO[]
  amount: number
}

const supplierBatchVisible = ref(false)
const supplierBatchLoading = ref(false)
const supplierBatchRows = ref<MrpSuggestionVO[]>([])
const supplierBatchGroups = ref<SupplierBatchGroup[]>([])
const supplierBatchForm = reactive({
  orderDate: '',
  expectDate: '',
  remark: 'MRP 按供应商分组转单生成'
})

/** 按建议供应商分组；未匹配（0）单独成组，便于提示用户补维护价格 */
function groupBySupplier(rows: MrpSuggestionVO[]): SupplierBatchGroup[] {
  const groupMap = new Map<string, SupplierBatchGroup>()
  rows.forEach(row => {
    const supplierId = row.supplierId && row.supplierId !== '0' ? row.supplierId : '0'
    let group = groupMap.get(supplierId)
    if (!group) {
      group = { supplierId, supplierName: row.supplierName || '', rows: [], amount: 0 }
      groupMap.set(supplierId, group)
    }
    group.rows.push(row)
    group.amount += Number(row.suggestQty || 0) * Number(row.suggestPrice || 0)
  })
  return Array.from(groupMap.values())
}

function openSupplierBatch() {
  if (!selectedRows.value.length) return
  if (selectedRows.value.some(row => row.suggestType !== 1)) {
    ElMessage.warning('按供应商分组转单只能勾选采购建议，请取消勾选生产建议')
    return
  }
  supplierBatchRows.value = [...selectedRows.value]
  supplierBatchGroups.value = groupBySupplier(selectedRows.value)
  supplierBatchForm.orderDate = form.planDate
  supplierBatchForm.expectDate = addDays(form.planDate, 7)
  supplierBatchForm.remark = 'MRP 按供应商分组转单生成'
  supplierBatchVisible.value = true
}

/** 分组结果回写：仅成功的建议行置为已转单，并写入对应供应商的订单号 */
function applySupplierBatchResult(res: MrpSupplierBatchResultVO) {
  const docNoMap = new Map<string, string>()
  res.groups.forEach(group => {
    if (!group.success) return
    group.items.forEach(item => {
      if (item.success) {
        docNoMap.set(String(item.suggestionId), item.docNo || group.docNo)
      }
    })
  })
  result.value?.suggestions.forEach(row => {
    const docNo = docNoMap.get(row.id)
    if (docNo) {
      row.convertStatus = 1
      row.convertType = 1
      row.convertDocNo = docNo
    }
  })
  tableRef.value?.clearSelection()
  selectedRows.value = []
}

async function onSupplierBatch() {
  if (!supplierBatchForm.orderDate) {
    ElMessage.warning('请选择下单日期')
    return
  }
  supplierBatchLoading.value = true
  try {
    const res = await mrpBatchToPurchaseOrderBySupplier({
      suggestionIds: supplierBatchRows.value.map(row => row.id),
      orderDate: supplierBatchForm.orderDate,
      expectDate: supplierBatchForm.expectDate || null,
      remark: supplierBatchForm.remark
    })
    applySupplierBatchResult(res)
    supplierBatchVisible.value = false
    if (res.failCount > 0) {
      ElMessage.warning(
        `按供应商转单完成：成功 ${res.successGroupCount} 组 / ${res.successCount} 条，失败 ${res.failGroupCount} 组 / ${res.failCount} 条`
      )
      const detail = res.groups
        .filter(group => !group.success)
        .map(group => `${group.supplierName || '未匹配供应商'}：${group.message}`)
        .join('\n')
      ElMessageBox.alert(detail, '部分供应商转单失败', {
        type: 'warning',
        confirmButtonText: '知道了'
      })
    } else {
      const docNos = res.groups.map(group => group.docNo).join('、')
      ElMessage.success(`已生成 ${res.successGroupCount} 张采购订单（草稿）：${docNos}`)
    }
  } finally {
    supplierBatchLoading.value = false
  }
}
</script>

<style scoped>
.mrp-page { padding: 0; }
.page-card { margin: 12px; }
.batch-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.batch-actions { display: flex; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.summary { display: flex; gap: 8px; }
.tip { color: #909399; font-size: 12px; }
.opt-sub { display: block; color: #909399; font-size: 12px; }
.produce-text { color: #e6a23c; }
.purchase-text { color: #409eff; }
.supplier-group { margin-bottom: 14px; }
.group-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
</style>
