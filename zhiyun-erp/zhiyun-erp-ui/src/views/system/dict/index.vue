<template>
  <CrudPage
    :search-fields="searchFields"
    :columns="columns"
    :rows="rows"
    :total="rows.length"
    @create="onCreate"
    @search="onSearch"
  />
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import CrudPage from '@/components/CrudPage.vue'
import type { SearchField, TableColumn } from '@/components/CrudPage.vue'
import { filterRows } from '@/utils/table'

const searchFields: SearchField[] = [
  { label: '字典类型', key: 'dictType' },
  { label: '字典标签', key: 'dictLabel' }
]

const columns: TableColumn[] = [
  { prop: 'dictType', label: '字典类型', width: 200 },
  { prop: 'dictLabel', label: '字典标签', width: 160 },
  { prop: 'dictValue', label: '字典值', width: 140 },
  { prop: 'orderNum', label: '排序', width: 80, align: 'center' },
  { prop: 'remark', label: '备注', minWidth: 200 },
  { prop: 'status', label: '状态', width: 90, align: 'center', type: 'status' }
]

const source = [
  { dictType: 'sys_user_status', dictLabel: '启用', dictValue: '1', orderNum: 1, remark: '用户正常状态', status: '启用' },
  { dictType: 'sys_user_status', dictLabel: '停用', dictValue: '0', orderNum: 2, remark: '用户禁用状态', status: '启用' },
  { dictType: 'inv_stock_status', dictLabel: '正常', dictValue: 'normal', orderNum: 1, remark: '库存正常', status: '启用' },
  { dictType: 'inv_stock_status', dictLabel: '预警', dictValue: 'warn', orderNum: 2, remark: '低于安全库存', status: '启用' },
  { dictType: 'trade_order_type', dictLabel: '采购', dictValue: 'purchase', orderNum: 1, remark: '采购单据', status: '启用' }
]

const rows = ref<Record<string, any>[]>(source)

function onSearch(query: Record<string, string>) {
  rows.value = filterRows(source, query)
}

function onCreate() {
  ElMessage.info('新增字典待接入 platform 的 sys_dict 接口')
}
</script>
