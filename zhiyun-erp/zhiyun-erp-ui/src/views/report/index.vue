<template>
  <div>
    <el-row :gutter="16" class="mb">
      <el-col v-for="item in summary" :key="item.label" :span="8">
        <el-card shadow="never">
          <div class="label">{{ item.label }}</div>
          <div class="value">{{ item.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never">
      <template #header>
        <div class="header">
          <span>销售毛利统计</span>
          <el-radio-group v-model="period" size="small">
            <el-radio-button label="本月" value="month" />
            <el-radio-button label="本季" value="quarter" />
            <el-radio-button label="本年" value="year" />
          </el-radio-group>
        </div>
      </template>

      <el-table :data="rows" border stripe>
        <el-table-column prop="customerName" label="客户" min-width="180" />
        <el-table-column prop="orderCount" label="订单数" width="100" align="right" />
        <el-table-column prop="salesAmount" label="销售额" width="140" align="right">
          <template #default="{ row }">{{ row.salesAmount.toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="costAmount" label="成本" width="140" align="right">
          <template #default="{ row }">{{ row.costAmount.toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="grossProfit" label="毛利" width="140" align="right">
          <template #default="{ row }">{{ row.grossProfit.toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="grossRate" label="毛利率(%)" width="120" align="right">
          <template #default="{ row }">{{ row.grossRate.toFixed(2) }}</template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

const period = ref('month')

const summary = [
  { label: '本月销售额', value: '¥ 464,000.00' },
  { label: '本月毛利额', value: '¥ 128,500.00' },
  { label: '库存总金额', value: '¥ 2,760,000.00' }
]

const rows = [
  { customerName: '华东机电有限公司', orderCount: 2, salesAmount: 144000, costAmount: 96000, grossProfit: 48000, grossRate: 33.33 },
  { customerName: '北方自动化设备厂', orderCount: 1, salesAmount: 320000, costAmount: 239500, grossProfit: 80500, grossRate: 25.16 }
]
</script>

<style scoped>
.mb {
  margin-bottom: 16px;
}

.label {
  color: #909399;
  font-size: 13px;
}

.value {
  margin-top: 8px;
  font-size: 24px;
  font-weight: 600;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
