<template>
  <div class="mrp-history-page">
    <!-- 查询条件 -->
    <el-card shadow="never" class="page-card">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="运算单号">
          <el-input v-model="query.keyword" clearable placeholder="MRP 单号" style="width: 200px"
            @keyup.enter="onSearch" />
        </el-form-item>
        <el-form-item label="运算日期">
          <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
            start-placeholder="开始日期" end-placeholder="结束日期" style="width: 240px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" @click="onSearch">查询</el-button>
          <el-button icon="Refresh" @click="onReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 历史列表 -->
    <el-card shadow="never" class="page-card">
      <el-table v-loading="loading" :data="rows" border stripe>
        <el-table-column prop="runNo" label="运算单号" width="160" />
        <el-table-column prop="planDate" label="运算日期" width="115" />
        <el-table-column label="需求截止" width="115">
          <template #default="{ row }">{{ row.dateTo || '不限' }}</template>
        </el-table-column>
        <el-table-column label="需求范围" width="150" align="center">
          <template #default="{ row }">
            <span>{{ row.demandOrderCount }} 张 / {{ row.demandCount }} 行</span>
          </template>
        </el-table-column>
        <el-table-column label="扣减口径" width="130" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.useStock" size="small" disable-transitions>扣库存</el-tag>
            <el-tag v-else size="small" type="info" disable-transitions>不扣库存</el-tag>
            <el-tag v-if="row.useStock && row.useReserved" size="small" type="warning" disable-transitions
              style="margin-left: 4px">扣预占</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="建议数" width="150" align="center">
          <template #default="{ row }">
            <el-tag type="warning" size="small" disable-transitions>生产 {{ row.produceCount }}</el-tag>
            <el-tag type="primary" size="small" disable-transitions style="margin-left: 4px">采购
              {{ row.purchaseCount }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="suggestionCount" label="建议总数" width="90" align="right" />
        <el-table-column prop="createTime" label="运算时间" min-width="160" />
        <el-table-column label="操作" width="110" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row.id)">查看明细</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无 MRP 运算历史" :image-size="70" />
        </template>
      </el-table>

      <div class="pager">
        <el-pagination v-model:current-page="query.pageNo" v-model:page-size="query.pageSize"
          :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData" @current-change="loadData" />
      </div>
    </el-card>

    <!-- 运算明细 -->
    <el-dialog v-model="detailVisible" title="MRP 运算明细" width="1000px" destroy-on-close>
      <template v-if="detail">
        <el-descriptions :column="3" border size="small" style="margin-bottom: 14px">
          <el-descriptions-item label="运算单号">{{ detail.runNo }}</el-descriptions-item>
          <el-descriptions-item label="运算日期">{{ detail.planDate }}</el-descriptions-item>
          <el-descriptions-item label="需求截止">{{ detail.dateTo || '不限' }}</el-descriptions-item>
          <el-descriptions-item label="需求范围">{{ detail.demandOrderCount }} 张 / {{ detail.demandCount }} 行
          </el-descriptions-item>
          <el-descriptions-item label="建议数量">生产 {{ detail.produceCount }} / 采购 {{ detail.purchaseCount }}
          </el-descriptions-item>
          <el-descriptions-item label="运算时间">{{ detail.createTime }}</el-descriptions-item>
        </el-descriptions>

        <el-table :data="detail.suggestions || []" border stripe max-height="420">
          <el-table-column label="层级" width="90" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.level === 0" type="info" size="small" disable-transitions>独立需求</el-tag>
              <span v-else>L{{ row.level }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="materialCode" label="物料编码" width="110" />
          <el-table-column label="物料名称" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">
              <span>{{ row.materialName }}</span>
              <span class="opt-sub">{{ row.spec }} / {{ row.unitName }}</span>
            </template>
          </el-table-column>
          <el-table-column label="毛需求" width="95" align="right">
            <template #default="{ row }">{{ fmt(row.demandQty) }}</template>
          </el-table-column>
          <el-table-column label="可用量" width="95" align="right">
            <template #default="{ row }">{{ fmt(row.availableQty) }}</template>
          </el-table-column>
          <el-table-column label="建议类型" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="row.suggestType === 2 ? 'warning' : 'primary'" size="small" disable-transitions>
                {{ row.suggestType === 2 ? '生产' : '采购' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="建议数量" width="100" align="right">
            <template #default="{ row }">
              <b :class="row.suggestType === 2 ? 'produce-text' : 'purchase-text'">{{ fmt(row.suggestQty) }}</b>
            </template>
          </el-table-column>
          <el-table-column label="建议供应商" width="150" show-overflow-tooltip>
            <template #default="{ row }">
              <template v-if="row.suggestType === 1">
                <span v-if="row.supplierId && row.supplierId !== '0'">{{ row.supplierName }}</span>
                <el-tag v-else type="danger" size="small" disable-transitions>未匹配</el-tag>
              </template>
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column label="转单状态" width="150" align="center">
            <template #default="{ row }">
              <el-tag :type="row.convertStatus === 1 ? 'success' : 'info'" size="small" disable-transitions>
                {{ row.convertStatus === 1 ? '已转单' : '未转单' }}
              </el-tag>
              <span v-if="row.convertStatus === 1 && row.convertDocNo" class="opt-sub">{{ row.convertDocNo }}</span>
            </template>
          </el-table-column>
        </el-table>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { getMrpRunDetail, pageMrpRun } from '@/api/production'
import type { MrpRunVO } from '@/api/production'

const loading = ref(false)
const rows = ref<MrpRunVO[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)

const query = reactive({
  keyword: '',
  pageNo: 1,
  pageSize: 10
})

/** 运算明细弹窗 */
const detailVisible = ref(false)
const detail = ref<MrpRunVO | null>(null)

function fmt(value?: number) {
  return Number(value || 0).toFixed(2)
}

async function loadData() {
  loading.value = true
  try {
    const res = await pageMrpRun({
      keyword: query.keyword || undefined,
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

function onSearch() {
  query.pageNo = 1
  loadData()
}

function onReset() {
  query.keyword = ''
  dateRange.value = null
  query.pageNo = 1
  loadData()
}

async function openDetail(id: string) {
  detail.value = await getMrpRunDetail(id)
  detailVisible.value = true
}

onMounted(loadData)
</script>

<style scoped>
.mrp-history-page { padding: 0; }
.page-card { margin: 12px; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.opt-sub { display: block; color: #909399; font-size: 12px; }
.produce-text { color: #e6a23c; }
.purchase-text { color: #409eff; }
</style>
