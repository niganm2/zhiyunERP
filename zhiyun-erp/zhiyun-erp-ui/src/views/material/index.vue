<template>
  <div class="page-card">
    <el-form :inline="true" class="search">
      <el-form-item label="关键字">
        <el-input
          v-model="query.keyword"
          placeholder="物料编码 / 名称"
          clearable
          style="width: 200px"
          @keyup.enter="onSearch"
        />
      </el-form-item>
      <el-form-item label="分类">
        <el-tree-select
          v-model="query.categoryId"
          :data="categories"
          :props="{ label: 'categoryName', value: 'id', children: 'children' }"
          check-strictly
          clearable
          placeholder="全部分类"
          style="width: 180px"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="onSearch">查询</el-button>
        <el-button icon="Refresh" @click="onReset">重置</el-button>
        <el-button type="success" icon="Plus" @click="openCreate">新增物料</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="materialCode" label="物料编码" width="140" />
      <el-table-column prop="materialName" label="物料名称" min-width="180" />
      <el-table-column prop="categoryName" label="分类" width="110" align="center" />
      <el-table-column prop="spec" label="规格型号" min-width="160" />
      <el-table-column prop="unitName" label="单位" width="80" align="center" />
      <el-table-column label="类型" width="100" align="center">
        <template #default="{ row }">{{ typeLabel(row.materialType) }}</template>
      </el-table-column>
      <el-table-column prop="safetyStock" label="安全库存" width="110" align="right" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="onToggleStatus(row)">
            {{ row.status === 1 ? '停用' : '启用' }}
          </el-button>
          <el-button link type="danger" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      background
      layout="total, sizes, prev, pager, next"
      :total="total"
      :page-size="query.pageSize"
      :page-sizes="[10, 20, 50, 100]"
      :current-page="query.pageNo"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑物料' : '新增物料'"
      width="620px"
      :close-on-click-modal="false"
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="物料编码" prop="materialCode">
              <el-input v-model="form.materialCode" placeholder="如 M-001" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物料名称" prop="materialName">
              <el-input v-model="form.materialName" placeholder="请输入物料名称" maxlength="128" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="物料分类" prop="categoryId">
              <el-select v-model="form.categoryId" placeholder="请选择分类" :teleported="false" style="width: 100%">
                <el-option v-for="c in flatCategories" :key="c.id" :label="c.label" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计量单位" prop="unitId">
              <el-select v-model="form.unitId" placeholder="请选择单位" :teleported="false" style="width: 100%">
                <el-option v-for="u in units" :key="u.id" :label="u.unitName" :value="u.id" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="物料类型" prop="materialType">
              <el-select v-model="form.materialType" placeholder="请选择类型" :teleported="false" style="width: 100%">
                <el-option v-for="(label, value) in TYPE_LABELS" :key="value" :label="label" :value="Number(value)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规格型号">
              <el-input v-model="form.spec" placeholder="如 1.2mm*1250" maxlength="128" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="安全库存">
              <el-input-number v-model="form.safetyStock" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="标准成本">
              <el-input-number v-model="form.standardCost" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  changeMaterialStatus,
  createMaterial,
  deleteMaterial,
  getCategoryTree,
  listUnits,
  pageMaterial,
  updateMaterial,
  type CategoryNode,
  type MaterialSavePayload,
  type MaterialVO,
  type UnitVO
} from '@/api/platform'

/** 物料类型字典：与 md_material.material_type 对应 */
const TYPE_LABELS: Record<number, string> = {
  1: '原材料',
  2: '半成品',
  3: '成品',
  4: '外购件'
}

const rows = ref<MaterialVO[]>([])
const categories = ref<CategoryNode[]>([])
const units = ref<UnitVO[]>([])
const total = ref(0)
const loading = ref(false)

/**
 * 把分类树拍平成下拉选项，label 用「父级 / 子级」拼接，
 * 弹窗内用普通 el-select 而不是 el-tree-select，避免树组件在弹窗中展开异常。
 */
const flatCategories = computed(() => {
  const out: Array<{ id: string; label: string }> = []
  const walk = (nodes: CategoryNode[], prefix: string) => {
    nodes.forEach((node) => {
      const label = prefix ? `${prefix} / ${node.categoryName}` : node.categoryName
      out.push({ id: node.id, label })
      if (node.children?.length) {
        walk(node.children, label)
      }
    })
  }
  walk(categories.value, '')
  return out
})

const query = reactive({
  keyword: '',
  categoryId: undefined as string | undefined,
  status: undefined as number | undefined,
  pageNo: 1,
  pageSize: 10
})

/** 弹窗状态 */
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
/** 非空表示编辑模式；同时保存 version 用于乐观锁 */
const editingId = ref<string | null>(null)
const editingVersion = ref<number | null>(null)

function emptyForm(): MaterialSavePayload {
  return {
    materialCode: '',
    materialName: '',
    categoryId: '',
    unitId: '',
    materialType: 1,
    spec: '',
    safetyStock: 0,
    standardCost: 0,
    status: 1,
    remark: ''
  }
}

const form = reactive<MaterialSavePayload>(emptyForm())

const rules: FormRules = {
  materialCode: [{ required: true, message: '请输入物料编码', trigger: 'blur' }],
  materialName: [{ required: true, message: '请输入物料名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择物料分类', trigger: 'change' }],
  unitId: [{ required: true, message: '请选择计量单位', trigger: 'change' }],
  materialType: [{ required: true, message: '请选择物料类型', trigger: 'change' }]
}

function typeLabel(type: number): string {
  return TYPE_LABELS[type] ?? '未知'
}

async function loadData() {
  loading.value = true
  try {
    // undefined 的字段不会被 axios 拼进 URL，等价于「不筛选」
    const page = await pageMaterial({ ...query })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  const [tree, unitList] = await Promise.all([getCategoryTree(), listUnits()])
  categories.value = tree
  units.value = unitList
}

function resetForm() {
  Object.assign(form, emptyForm())
  editingId.value = null
  editingVersion.value = null
  formRef.value?.clearValidate()
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: MaterialVO) {
  resetForm()
  editingId.value = row.id
  editingVersion.value = row.version
  Object.assign(form, {
    id: row.id,
    version: row.version,
    materialCode: row.materialCode,
    materialName: row.materialName,
    categoryId: row.categoryId,
    unitId: row.unitId,
    materialType: row.materialType,
    spec: row.spec ?? '',
    safetyStock: Number(row.safetyStock ?? 0),
    standardCost: Number(row.standardCost ?? 0),
    status: row.status,
    remark: row.remark ?? ''
  })
  dialogVisible.value = true
}

async function onSubmit() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (editingId.value) {
        await updateMaterial({ ...form, id: editingId.value, version: editingVersion.value ?? undefined })
        ElMessage.success('修改成功')
      } else {
        // 新增时 id / version 传 undefined，不会被序列化到请求体
        await createMaterial({ ...form, id: undefined, version: undefined })
        ElMessage.success('新增成功')
      }
      dialogVisible.value = false
      loadData()
    } finally {
      saving.value = false
    }
  })
}

async function onToggleStatus(row: MaterialVO) {
  const nextStatus = row.status === 1 ? 0 : 1
  const action = nextStatus === 0 ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(`确定要${action}物料「${row.materialName}」吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await changeMaterialStatus(row.id, nextStatus)
  ElMessage.success(`${action}成功`)
  loadData()
}

async function onDelete(row: MaterialVO) {
  try {
    await ElMessageBox.confirm(
      `确定要删除物料「${row.materialName}」吗？删除后不可恢复，被 BOM 引用的物料只能停用。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  await deleteMaterial(row.id)
  ElMessage.success('删除成功')
  // 删除后当前页可能为空，回退到第一页
  if (rows.value.length === 1 && query.pageNo > 1) {
    query.pageNo -= 1
  }
  loadData()
}

function onSearch() {
  query.pageNo = 1
  loadData()
}

function onReset() {
  query.keyword = ''
  query.categoryId = undefined
  query.status = undefined
  query.pageNo = 1
  loadData()
}

function onPageChange(page: number) {
  query.pageNo = page
  loadData()
}

function onSizeChange(size: number) {
  query.pageSize = size
  query.pageNo = 1
  loadData()
}

onMounted(() => {
  loadOptions()
  loadData()
})
</script>

<style scoped>
.search {
  margin-bottom: 4px;
}

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
