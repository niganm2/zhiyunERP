<template>
  <div class="page-card">
    <el-form v-if="searchFields.length" :inline="true" class="search">
      <el-form-item v-for="f in searchFields" :key="f.key" :label="f.label">
        <el-input
          v-model="query[f.key]"
          :placeholder="f.placeholder || `请输入${f.label}`"
          clearable
          style="width: 180px"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="onSearch">查询</el-button>
        <el-button icon="Refresh" @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <el-button type="primary" icon="Plus" @click="emit('create')">新增</el-button>
      <slot name="toolbar" />
      <span class="total">共 {{ total }} 条</span>
    </div>

    <el-table :data="rows" border stripe>
      <el-table-column
        v-for="c in columns"
        :key="c.prop"
        :prop="c.prop"
        :label="c.label"
        :width="c.width"
        :min-width="c.minWidth"
        :align="c.align || 'left'"
        show-overflow-tooltip
      >
        <template #default="{ row }">
          <el-tag v-if="c.type === 'status'" :type="tagType(row[c.prop])">
            {{ row[c.prop] }}
          </el-tag>
          <span v-else-if="c.type === 'money'">{{ formatMoney(row[c.prop]) }}</span>
          <span v-else>{{ row[c.prop] }}</span>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      background
      layout="total, sizes, prev, pager, next"
      :total="total"
      :page-size="pageSize"
      :current-page="pageNo"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'

export interface SearchField {
  label: string
  key: string
  placeholder?: string
}

export interface TableColumn {
  prop: string
  label: string
  width?: number
  minWidth?: number
  align?: 'left' | 'center' | 'right'
  /** status: 用 el-tag 渲染；money: 保留两位小数 */
  type?: 'status' | 'money'
}

const props = withDefaults(
  defineProps<{
    searchFields?: SearchField[]
    columns: TableColumn[]
    rows: Record<string, any>[]
    total?: number
  }>(),
  { searchFields: () => [], total: 0 }
)

const emit = defineEmits<{
  (e: 'search', query: Record<string, string>): void
  (e: 'create'): void
}>()

const query = reactive<Record<string, string>>({})
const pageNo = ref(1)
const pageSize = ref(10)

function onSearch() {
  emit('search', { ...query })
}

function onReset() {
  Object.keys(query).forEach((key) => delete query[key])
  pageNo.value = 1
  emit('search', {})
}

function onPageChange(page: number) {
  pageNo.value = page
}

function onSizeChange(size: number) {
  pageSize.value = size
  pageNo.value = 1
}

function tagType(value: unknown) {
  const text = String(value)
  if (['启用', '已审核', '正常', '已完成', '已入库', '已出库'].includes(text)) return 'success'
  if (['待审核', '待处理', '待入库', '待出库', '预警'].includes(text)) return 'warning'
  if (['停用', '作废', '已取消'].includes(text)) return 'info'
  return 'primary'
}

function formatMoney(value: unknown) {
  const num = Number(value)
  return Number.isNaN(num) ? '-' : num.toFixed(2)
}

// props 仅用于模板绑定，避免 TS 未使用告警
void props
</script>

<style scoped>
.search {
  margin-bottom: 4px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.total {
  margin-left: auto;
  color: #909399;
  font-size: 13px;
}

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
