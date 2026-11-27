<template>
  <el-card shadow="never" class="page-card">
    <el-tabs v-model="activeTab">
      <!-- ==================== 库存余额 ==================== -->
      <el-tab-pane label="库存余额" name="balance">
        <el-form :inline="true" @submit.prevent>
          <el-form-item label="物料">
            <el-select v-model="balanceQuery.materialId" placeholder="全部" clearable filterable style="width: 200px">
              <el-option v-for="m in materialOptions" :key="m.id" :label="`${m.materialCode} ${m.materialName}`" :value="m.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="仓库">
            <el-select v-model="balanceQuery.warehouseId" placeholder="全部" clearable style="width: 160px"
              @change="onBalanceWarehouseChange">
              <el-option v-for="w in warehouseOptions" :key="w.id" :label="w.warehouseName" :value="w.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="货位">
            <el-select v-model="balanceQuery.locationId" placeholder="全部" clearable style="width: 170px">
              <el-option v-for="l in balanceLocations" :key="l.id" :label="`${l.locationCode} ${l.locationName}`" :value="l.id" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-switch v-model="balanceQuery.onlyPositive" active-text="只看有库存" style="margin-right: 12px" />
            <el-button type="primary" icon="Search" @click="loadBalance(1)">查询</el-button>
            <el-button icon="Refresh" @click="resetBalance">重置</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="balanceRows" v-loading="balanceLoading" border stripe>
          <el-table-column prop="materialCode" label="物料编码" width="110" />
          <el-table-column label="物料名称" min-width="170" show-overflow-tooltip>
            <template #default="{ row }">
              <span>{{ row.materialName }}</span>
              <span class="opt-sub">{{ row.spec }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
          <el-table-column prop="warehouseName" label="仓库" width="110" show-overflow-tooltip />
          <el-table-column label="货位" width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ row.locationCode ? `${row.locationCode} ${row.locationName}` : '未指定' }}</template>
          </el-table-column>
          <el-table-column label="在库数量" width="110" align="right">
            <template #default="{ row }">{{ Number(row.qtyOnHand).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="锁定数量" width="100" align="right">
            <template #default="{ row }">{{ Number(row.qtyLocked).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="可用数量" width="100" align="right">
            <template #default="{ row }">
              <span :class="{ 'warn-text': Number(row.availableQty) <= 0 }">{{ Number(row.availableQty).toFixed(2) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="移动加权均价" width="120" align="right">
            <template #default="{ row }">{{ Number(row.avgCost).toFixed(4) }}</template>
          </el-table-column>
          <el-table-column label="库存金额(元)" width="120" align="right">
            <template #default="{ row }">{{ Number(row.stockAmount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column prop="version" label="版本" width="70" align="center" />
          <el-table-column prop="updateTime" label="最后变动" width="160" />
          <el-table-column label="操作" width="80" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openLedger(row)">台账</el-button>
            </template>
          </el-table-column>
          <template #empty>暂无库存记录，采购入库审核后会自动生成库存余额</template>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="balanceTotal"
          v-model:current-page="balanceQuery.pageNo" v-model:page-size="balanceQuery.pageSize"
          :page-sizes="[10, 20, 50]" @current-change="loadBalance()" @size-change="loadBalance(1)" />
      </el-tab-pane>

      <!-- ==================== 库存台账 ==================== -->
      <el-tab-pane label="库存台账" name="ledger">
        <el-form :inline="true" @submit.prevent>
          <el-form-item label="物料">
            <el-select v-model="txnQuery.materialId" placeholder="全部" clearable filterable style="width: 200px">
              <el-option v-for="m in materialOptions" :key="m.id" :label="`${m.materialCode} ${m.materialName}`" :value="m.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="业务类型">
            <el-select v-model="txnQuery.bizType" placeholder="全部" clearable style="width: 130px">
              <el-option v-for="(label, value) in STOCK_BIZ_TYPES" :key="value" :label="label" :value="Number(value)" />
            </el-select>
          </el-form-item>
          <el-form-item label="方向">
            <el-select v-model="txnQuery.direction" placeholder="全部" clearable style="width: 110px">
              <el-option v-for="(label, value) in STOCK_DIRECTIONS" :key="value" :label="label" :value="Number(value)" />
            </el-select>
          </el-form-item>
          <el-form-item label="业务单号">
            <el-input v-model="txnQuery.bizDocNo" placeholder="单号模糊查询" clearable style="width: 170px" @keyup.enter="loadTxn(1)" />
          </el-form-item>
          <el-form-item label="记账日期">
            <el-date-picker v-model="txnDateRange" type="daterange" value-format="YYYY-MM-DD"
              start-placeholder="开始" end-placeholder="结束" style="width: 240px" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="loadTxn(1)">查询</el-button>
            <el-button icon="Refresh" @click="resetTxn">重置</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="txnRows" v-loading="txnLoading" border stripe>
          <el-table-column prop="txnNo" label="台账号" width="150" />
          <el-table-column prop="bizTypeName" label="业务类型" width="100" align="center" />
          <el-table-column label="方向" width="80" align="center">
            <template #default="{ row }">
              <el-tag :type="row.direction === 1 ? 'success' : 'danger'" disable-transitions>{{ row.directionName }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="bizDocNo" label="业务单号" width="160" show-overflow-tooltip />
          <el-table-column prop="lineNo" label="行号" width="70" align="center" />
          <el-table-column label="物料" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ row.materialCode }} {{ row.materialName }}</template>
          </el-table-column>
          <el-table-column prop="warehouseName" label="仓库" width="100" show-overflow-tooltip />
          <el-table-column label="货位" width="130" show-overflow-tooltip>
            <template #default="{ row }">{{ row.locationCode ? `${row.locationCode} ${row.locationName}` : '未指定' }}</template>
          </el-table-column>
          <el-table-column label="数量" width="100" align="right">
            <template #default="{ row }">{{ Number(row.qty).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="变动前" width="100" align="right">
            <template #default="{ row }">{{ Number(row.qtyBefore).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="变动后" width="100" align="right">
            <template #default="{ row }">{{ Number(row.qtyAfter).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="单位成本" width="100" align="right">
            <template #default="{ row }">{{ Number(row.unitCost).toFixed(4) }}</template>
          </el-table-column>
          <el-table-column label="金额(元)" width="100" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column prop="operator" label="操作人" width="90" />
          <el-table-column prop="createTime" label="记账时间" width="160" />
          <template #empty>暂无台账流水</template>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="txnTotal"
          v-model:current-page="txnQuery.pageNo" v-model:page-size="txnQuery.pageSize"
          :page-sizes="[10, 20, 50]" @current-change="loadTxn()" @size-change="loadTxn(1)" />
      </el-tab-pane>

      <!-- ==================== 库存预占 ==================== -->
      <el-tab-pane label="库存预占" name="reservation">
        <el-form :inline="true" @submit.prevent>
          <el-form-item label="业务单号">
            <el-input v-model="reservationQuery.bizDocNo" placeholder="销售订单号模糊查询" clearable style="width: 180px"
              @keyup.enter="loadReservation(1)" />
          </el-form-item>
          <el-form-item label="物料">
            <el-select v-model="reservationQuery.materialId" placeholder="全部" clearable filterable style="width: 200px">
              <el-option v-for="m in materialOptions" :key="m.id" :label="`${m.materialCode} ${m.materialName}`" :value="m.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="仓库">
            <el-select v-model="reservationQuery.warehouseId" placeholder="全部" clearable style="width: 160px">
              <el-option v-for="w in warehouseOptions" :key="w.id" :label="w.warehouseName" :value="w.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="reservationQuery.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(v, k) in RESERVATION_STATUS" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="loadReservation(1)">查询</el-button>
            <el-button icon="Refresh" @click="resetReservation">重置</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="reservationRows" v-loading="reservationLoading" border stripe>
          <el-table-column prop="bizDocNo" label="业务单号" width="165" show-overflow-tooltip />
          <el-table-column prop="bizTypeName" label="业务类型" width="120" align="center" />
          <el-table-column prop="lineNo" label="行号" width="65" align="center" />
          <el-table-column label="物料" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <span>{{ row.materialCode }} {{ row.materialName }}</span>
              <span class="opt-sub">{{ row.spec }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
          <el-table-column prop="warehouseName" label="仓库" width="110" show-overflow-tooltip />
          <el-table-column label="剩余预占量" width="110" align="right">
            <template #default="{ row }">
              <span :class="{ 'warn-text': row.status === 0 }">{{ Number(row.qty).toFixed(2) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="95" align="center">
            <template #default="{ row }">
              <el-tag :type="RESERVATION_STATUS[row.status as keyof typeof RESERVATION_STATUS]?.type" disable-transitions>
                {{ row.statusName }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="预占时间" width="160" />
          <el-table-column label="核销/释放时间" width="160">
            <template #default="{ row }">{{ row.confirmTime || '-' }}</template>
          </el-table-column>
          <template #empty>暂无预占记录，销售订单审核时会按发货仓库预占库存</template>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="reservationTotal"
          v-model:current-page="reservationQuery.pageNo" v-model:page-size="reservationQuery.pageSize"
          :page-sizes="[10, 20, 50]" @current-change="loadReservation()" @size-change="loadReservation(1)" />
      </el-tab-pane>
    </el-tabs>

    <!-- 单条库存的台账抽屉 -->
    <el-drawer v-model="drawerVisible" :title="drawerTitle" size="880px" destroy-on-close>
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="业务类型">
          <el-select v-model="drawerQuery.bizType" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(label, value) in STOCK_BIZ_TYPES" :key="value" :label="label" :value="Number(value)" />
          </el-select>
        </el-form-item>
        <el-form-item label="方向">
          <el-select v-model="drawerQuery.direction" placeholder="全部" clearable style="width: 110px">
            <el-option v-for="(label, value) in STOCK_DIRECTIONS" :key="value" :label="label" :value="Number(value)" />
          </el-select>
        </el-form-item>
        <el-form-item label="业务单号">
          <el-input v-model="drawerQuery.bizDocNo" placeholder="模糊查询" clearable style="width: 160px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" @click="loadDrawer(1)">查询</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="drawerRows" v-loading="drawerLoading" border size="small">
        <el-table-column prop="txnNo" label="台账号" width="140" />
        <el-table-column prop="bizTypeName" label="类型" width="90" />
        <el-table-column label="方向" width="70" align="center">
          <template #default="{ row }">
            <el-tag :type="row.direction === 1 ? 'success' : 'danger'" size="small" disable-transitions>{{ row.directionName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="bizDocNo" label="业务单号" width="150" show-overflow-tooltip />
        <el-table-column label="数量" width="90" align="right">
          <template #default="{ row }">{{ Number(row.qty).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column label="变动前" width="90" align="right">
          <template #default="{ row }">{{ Number(row.qtyBefore).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column label="变动后" width="90" align="right">
          <template #default="{ row }">{{ Number(row.qtyAfter).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column label="单位成本" width="90" align="right">
          <template #default="{ row }">{{ Number(row.unitCost).toFixed(4) }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="记账时间" width="155" />
      </el-table>

      <el-pagination class="pager" background layout="total, prev, pager, next" :total="drawerTotal"
        v-model:current-page="drawerQuery.pageNo" v-model:page-size="drawerQuery.pageSize"
        @current-change="loadDrawer()" />

      <template #footer>
        <el-button @click="drawerVisible = false">关闭</el-button>
      </template>
    </el-drawer>
  </el-card>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { listLocationOptions, listMaterialOptions, listWarehouseOptions } from '@/api/platform'
import type { LocationOptionVO, MaterialOptionVO, WarehouseOptionVO } from '@/api/platform'
import { pageStock, pageStockTxn, pageReservation, STOCK_BIZ_TYPES, STOCK_DIRECTIONS, RESERVATION_STATUS } from '@/api/inventory'
import type { ReservationVO, StockTxnVO, StockVO } from '@/api/inventory'

const activeTab = ref<'balance' | 'ledger' | 'reservation'>('balance')
const materialOptions = ref<MaterialOptionVO[]>([])
const warehouseOptions = ref<WarehouseOptionVO[]>([])
const locationOptions = ref<LocationOptionVO[]>([])

// ==================== 库存余额 ====================

const balanceLoading = ref(false)
const balanceRows = ref<StockVO[]>([])
const balanceTotal = ref(0)
const balanceQuery = reactive({
  materialId: undefined as string | undefined,
  warehouseId: undefined as string | undefined,
  locationId: undefined as string | undefined,
  onlyPositive: true,
  pageNo: 1,
  pageSize: 10
})

/** 货位下拉按已选仓库过滤；未选仓库时展示全部货位 */
const balanceLocations = computed(() =>
  locationOptions.value.filter(l => !balanceQuery.warehouseId || l.warehouseId === balanceQuery.warehouseId)
)

async function loadBalance(pageNo?: number) {
  if (pageNo) balanceQuery.pageNo = pageNo
  balanceLoading.value = true
  try {
    const res = await pageStock({
      materialId: balanceQuery.materialId,
      warehouseId: balanceQuery.warehouseId,
      locationId: balanceQuery.locationId,
      onlyPositive: balanceQuery.onlyPositive,
      pageNo: balanceQuery.pageNo,
      pageSize: balanceQuery.pageSize
    })
    balanceRows.value = res.records
    balanceTotal.value = res.total
  } finally {
    balanceLoading.value = false
  }
}

function onBalanceWarehouseChange() {
  // 换仓库后已选货位可能不属于新仓库，直接清空
  balanceQuery.locationId = undefined
}

function resetBalance() {
  balanceQuery.materialId = undefined
  balanceQuery.warehouseId = undefined
  balanceQuery.locationId = undefined
  balanceQuery.onlyPositive = true
  loadBalance(1)
}

// ==================== 库存台账 ====================

const txnLoading = ref(false)
const txnRows = ref<StockTxnVO[]>([])
const txnTotal = ref(0)
const txnDateRange = ref<[string, string] | null>(null)
const txnQuery = reactive({
  materialId: undefined as string | undefined,
  warehouseId: undefined as string | undefined,
  bizType: undefined as number | undefined,
  direction: undefined as number | undefined,
  bizDocNo: '',
  pageNo: 1,
  pageSize: 10
})

async function loadTxn(pageNo?: number) {
  if (pageNo) txnQuery.pageNo = pageNo
  txnLoading.value = true
  try {
    const res = await pageStockTxn({
      materialId: txnQuery.materialId,
      warehouseId: txnQuery.warehouseId,
      bizType: txnQuery.bizType,
      direction: txnQuery.direction,
      bizDocNo: txnQuery.bizDocNo || undefined,
      dateFrom: txnDateRange.value?.[0],
      dateTo: txnDateRange.value?.[1],
      pageNo: txnQuery.pageNo,
      pageSize: txnQuery.pageSize
    })
    txnRows.value = res.records
    txnTotal.value = res.total
  } finally {
    txnLoading.value = false
  }
}

function resetTxn() {
  txnQuery.materialId = undefined
  txnQuery.warehouseId = undefined
  txnQuery.bizType = undefined
  txnQuery.direction = undefined
  txnQuery.bizDocNo = ''
  txnDateRange.value = null
  loadTxn(1)
}

// ==================== 单条库存的台账抽屉 ====================

const drawerVisible = ref(false)
const drawerLoading = ref(false)
const drawerTitle = ref('')
const drawerRows = ref<StockTxnVO[]>([])
const drawerTotal = ref(0)
const drawerQuery = reactive({
  materialId: undefined as string | undefined,
  warehouseId: undefined as string | undefined,
  locationId: undefined as string | undefined,
  bizType: undefined as number | undefined,
  direction: undefined as number | undefined,
  bizDocNo: '',
  pageNo: 1,
  pageSize: 10
})

function openLedger(row: StockVO) {
  drawerTitle.value = `${row.materialCode} ${row.materialName} · ${row.warehouseName} · ${row.locationCode || '未指定货位'}`
  drawerQuery.materialId = row.materialId
  drawerQuery.warehouseId = row.warehouseId
  drawerQuery.locationId = row.locationId
  drawerQuery.bizType = undefined
  drawerQuery.direction = undefined
  drawerQuery.bizDocNo = ''
  drawerQuery.pageNo = 1
  drawerVisible.value = true
  loadDrawer(1)
}

async function loadDrawer(pageNo?: number) {
  if (pageNo) drawerQuery.pageNo = pageNo
  drawerLoading.value = true
  try {
    const res = await pageStockTxn({
      materialId: drawerQuery.materialId,
      warehouseId: drawerQuery.warehouseId,
      locationId: drawerQuery.locationId,
      bizType: drawerQuery.bizType,
      direction: drawerQuery.direction,
      bizDocNo: drawerQuery.bizDocNo || undefined,
      pageNo: drawerQuery.pageNo,
      pageSize: drawerQuery.pageSize
    })
    drawerRows.value = res.records
    drawerTotal.value = res.total
  } finally {
    drawerLoading.value = false
  }
}

// ==================== 库存预占 ====================

const reservationLoading = ref(false)
const reservationRows = ref<ReservationVO[]>([])
const reservationTotal = ref(0)
const reservationQuery = reactive({
  bizDocNo: '',
  materialId: undefined as string | undefined,
  warehouseId: undefined as string | undefined,
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

async function loadReservation(pageNo?: number) {
  if (pageNo) reservationQuery.pageNo = pageNo
  reservationLoading.value = true
  try {
    const res = await pageReservation({
      bizDocNo: reservationQuery.bizDocNo || undefined,
      materialId: reservationQuery.materialId,
      warehouseId: reservationQuery.warehouseId,
      status: reservationQuery.status,
      pageNo: reservationQuery.pageNo,
      pageSize: reservationQuery.pageSize
    })
    reservationRows.value = res.records
    reservationTotal.value = res.total
  } finally {
    reservationLoading.value = false
  }
}

function resetReservation() {
  reservationQuery.bizDocNo = ''
  reservationQuery.materialId = undefined
  reservationQuery.warehouseId = undefined
  reservationQuery.status = undefined
  loadReservation(1)
}

onMounted(async () => {
  const [materials, warehouses, locations] = await Promise.all([
    listMaterialOptions(),
    listWarehouseOptions(),
    listLocationOptions()
  ])
  materialOptions.value = materials
  warehouseOptions.value = warehouses
  locationOptions.value = locations
  loadBalance()
  loadTxn()
  loadReservation()
})
</script>

<style scoped>
.page-card { margin: 12px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.opt-sub { display: block; color: #909399; font-size: 12px; }
.warn-text { color: #f56c6c; font-weight: 600; }
</style>
