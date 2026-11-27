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
  { label: '编码', key: 'code' },
  { label: '名称', key: 'name' },
  { label: '类型', key: 'type' }
]

const columns: TableColumn[] = [
  { prop: 'code', label: '编码', width: 140 },
  { prop: 'name', label: '名称', minWidth: 180 },
  { prop: 'type', label: '类型', width: 110, align: 'center' },
  { prop: 'contact', label: '联系人', width: 120 },
  { prop: 'phone', label: '联系电话', width: 150 },
  { prop: 'creditDays', label: '账期(天)', width: 110, align: 'right' },
  { prop: 'creditLimit', label: '信用额度', width: 130, align: 'right', type: 'money' },
  { prop: 'status', label: '状态', width: 90, align: 'center', type: 'status' }
]

const source = [
  { code: 'C-0001', name: '华东机电有限公司', type: '客户', contact: '李经理', phone: '13900000001', creditDays: 30, creditLimit: 500000, status: '启用' },
  { code: 'C-0002', name: '北方自动化设备厂', type: '客户', contact: '赵总', phone: '13900000002', creditDays: 45, creditLimit: 800000, status: '启用' },
  { code: 'S-0001', name: '宝钢钢铁贸易', type: '供应商', contact: '王主管', phone: '13900000003', creditDays: 15, creditLimit: 300000, status: '启用' },
  { code: 'S-0002', name: '南山铝业', type: '供应商', contact: '陈经理', phone: '13900000004', creditDays: 30, creditLimit: 600000, status: '停用' }
]

const rows = ref<Record<string, any>[]>(source)

function onSearch(query: Record<string, string>) {
  rows.value = filterRows(source, query)
}

function onCreate() {
  ElMessage.info('新增往来单位待接入 platform 的 md_partner 接口')
}
</script>
