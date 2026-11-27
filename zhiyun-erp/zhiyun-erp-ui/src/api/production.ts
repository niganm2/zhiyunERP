import request from '@/utils/request'
import type { PageResult } from './platform'

// ==================== 生产工单 ====================

/** 工单状态：0 草稿 / 1 已下达 / 2 生产中 / 3 已完工 / 4 已关闭 */
export const WORK_ORDER_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '已下达', type: 'primary' },
  2: { label: '生产中', type: 'warning' },
  3: { label: '已完工', type: 'success' },
  4: { label: '已关闭', type: 'danger' }
} as const

/** 工单用料明细（仅详情接口返回） */
export interface WorkOrderLineVO {
  id: string
  workOrderId: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  requireQty: number
  issuedQty: number
  remainQty: number
  lineNo: number
}

/** 工单头部；列表接口 lines 为 null，详情接口才返回用料明细 */
export interface WorkOrderVO {
  id: string
  woNo: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  planQty: number
  finishedQty: number
  remainQty: number
  planStart: string
  planEnd: string
  actualStart: string | null
  actualEnd: string | null
  status: number
  remark: string
  createTime: string
  lineCount: number
  lines: WorkOrderLineVO[] | null
}

/** 工单用料明细入参 */
export interface WorkOrderLineSavePayload {
  materialId: string
  requireQty: number
}

/** 工单新增/修改入参：修改时带 id，明细全量提交 */
export interface WorkOrderSavePayload {
  id?: string
  materialId: string
  planQty: number
  planStart: string
  planEnd: string
  remark?: string
  lines: WorkOrderLineSavePayload[]
}

/** 工单分页查询 */
export function pageWorkOrder(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<WorkOrderVO>>('/production/work-order/page', { params })
}

/** 工单详情（含用料明细） */
export function getWorkOrderDetail(id: string) {
  return request.get<unknown, WorkOrderVO>(`/production/work-order/${id}`)
}

/** 新增工单（草稿），返回主键 */
export function createWorkOrder(data: WorkOrderSavePayload) {
  return request.post<unknown, string>('/production/work-order', data)
}

/** 修改工单（仅草稿可改，明细全量替换） */
export function updateWorkOrder(data: WorkOrderSavePayload) {
  return request.put<unknown, void>('/production/work-order', data)
}

/** 下达工单：草稿 → 已下达 */
export function releaseWorkOrder(id: string) {
  return request.put<unknown, void>(`/production/work-order/${id}/release`)
}

/** 关闭工单：已下达 / 生产中 → 已关闭 */
export function closeWorkOrder(id: string) {
  return request.put<unknown, void>(`/production/work-order/${id}/close`)
}

/** 删除工单（仅草稿可删） */
export function deleteWorkOrder(id: string) {
  return request.delete<unknown, void>(`/production/work-order/${id}`)
}

// ==================== 生产领料 ====================

/** 领料单状态：0 草稿 / 1 已领料（终态） */
export const ISSUE_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '已领料', type: 'success' }
} as const

/** 领料明细行（仅详情接口返回） */
export interface IssueLineVO {
  id: string
  issueId: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  qty: number
  sourceLineId: string
  sourceLineNo: number
  locationId: string
  locationCode: string
  locationName: string
  lineNo: number
}

/** 领料单头部；列表接口 lines 为 null，详情接口才返回明细 */
export interface IssueVO {
  id: string
  issueNo: string
  workOrderId: string
  workOrderNo: string
  productName: string
  warehouseId: string
  warehouseCode: string
  warehouseName: string
  issueDate: string
  status: number
  remark: string
  createTime: string
  lineCount: number
  lines: IssueLineVO[] | null
}

/** 领料明细入参：sourceLineId 为工单用料行 ID */
export interface IssueLineSavePayload {
  sourceLineId: string
  materialId: string
  qty: number
  locationId?: string
}

/** 领料单新增/修改入参：修改时带 id，明细全量提交 */
export interface IssueSavePayload {
  id?: string
  workOrderId: string
  warehouseId: string
  issueDate: string
  remark?: string
  lines: IssueLineSavePayload[]
}

/** 领料单分页查询 */
export function pageMaterialIssue(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<IssueVO>>('/production/material-issue/page', { params })
}

/** 领料单详情（含明细） */
export function getMaterialIssueDetail(id: string) {
  return request.get<unknown, IssueVO>(`/production/material-issue/${id}`)
}

/** 新增领料单（草稿），返回主键 */
export function createMaterialIssue(data: IssueSavePayload) {
  return request.post<unknown, string>('/production/material-issue', data)
}

/** 修改领料单（仅草稿可改，明细全量替换） */
export function updateMaterialIssue(data: IssueSavePayload) {
  return request.put<unknown, void>('/production/material-issue', data)
}

/** 审核领料：扣减库存、回写工单已领用数量，不可撤销 */
export function auditMaterialIssue(id: string) {
  return request.put<unknown, void>(`/production/material-issue/${id}/audit`)
}

/** 删除领料单（仅草稿可删） */
export function deleteMaterialIssue(id: string) {
  return request.delete<unknown, void>(`/production/material-issue/${id}`)
}

// ==================== 完工入库 ====================

/** 完工单状态：0 草稿 / 1 已入库（终态） */
export const COMPLETION_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '已入库', type: 'success' }
} as const

/** 完工入库单：单位成本与成本合计由后端审核时按领料成本估算 */
export interface CompletionVO {
  id: string
  completionNo: string
  workOrderId: string
  workOrderNo: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  warehouseId: string
  warehouseCode: string
  warehouseName: string
  qty: number
  unitCost: number
  totalCost: number
  completeDate: string
  status: number
  remark: string
  createTime: string
}

/** 完工单新增/修改入参：成本不传，后端按领料成本估算 */
export interface CompletionSavePayload {
  id?: string
  workOrderId: string
  warehouseId: string
  qty: number
  completeDate: string
  remark?: string
}

/** 完工单分页查询 */
export function pageCompletion(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<CompletionVO>>('/production/completion/page', { params })
}

/** 完工单详情 */
export function getCompletionDetail(id: string) {
  return request.get<unknown, CompletionVO>(`/production/completion/${id}`)
}

/** 新增完工单（草稿），返回主键 */
export function createCompletion(data: CompletionSavePayload) {
  return request.post<unknown, string>('/production/completion', data)
}

/** 修改完工单（仅草稿可改） */
export function updateCompletion(data: CompletionSavePayload) {
  return request.put<unknown, void>('/production/completion', data)
}

/** 审核完工入库：增加成品库存并回写工单，不可撤销 */
export function auditCompletion(id: string) {
  return request.put<unknown, void>(`/production/completion/${id}/audit`)
}

/** 删除完工单（仅草稿可删） */
export function deleteCompletion(id: string) {
  return request.delete<unknown, void>(`/production/completion/${id}`)
}

// ==================== MRP 运算 ====================

/** MRP 运算参数 */
export interface MrpRunParams {
  /** 运算日期 */
  planDate: string
  /** 需求截止日期（可选，只纳入交货日期不晚于该日的销售订单） */
  dateTo?: string
  /** 是否扣减库存 */
  useStock: boolean
  /** 是否扣减已预占量 */
  useReserved: boolean
}

/** MRP 建议行 */
export interface MrpSuggestionVO {
  /** 建议行主键：运算落表后返回，转单时用于回写转单标记 */
  id: string
  level: number
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  demandQty: number
  stockQty: number
  reservedQty: number
  availableQty: number
  suggestQty: number
  /** 1 采购建议 / 2 生产建议 */
  suggestType: number
  bomCode: string
  source: string
  /** 建议供应商 ID：来自供应商价格，0 表示未匹配（仅采购建议有值） */
  supplierId: string
  /** 建议供应商名称 */
  supplierName: string
  /** 建议未税单价（来自供应商价格） */
  suggestPrice: number
  /** 建议税率（来自供应商价格） */
  taxRate: number
  /** 转单状态：0 未转单 / 1 已转单 */
  convertStatus: number
  /** 转单类型：1 转采购订单 / 2 转生产工单 */
  convertType: number | null
  /** 转单生成的单据号 */
  convertDocNo: string
  /** 转单时间 */
  convertTime: string | null
}

/** MRP 运算结果 */
export interface MrpResultVO {
  runId: string
  runNo: string
  planDate: string
  demandOrderCount: number
  demandCount: number
  suggestionCount: number
  purchaseCount: number
  produceCount: number
  suggestions: MrpSuggestionVO[]
}

/** MRP 运算批次（历史查询）；列表接口 suggestions 为 null，详情才返回明细 */
export interface MrpRunVO {
  id: string
  runNo: string
  planDate: string
  dateTo: string | null
  useStock: boolean
  useReserved: boolean
  demandOrderCount: number
  demandCount: number
  suggestionCount: number
  purchaseCount: number
  produceCount: number
  createTime: string
  suggestions: MrpSuggestionVO[] | null
}

/** MRP 历史查询参数 */
export interface MrpRunQuery {
  keyword?: string
  dateFrom?: string
  dateTo?: string
  pageNo: number
  pageSize: number
}

/** 生产建议转生产工单参数 */
export interface MrpToWorkOrderParams {
  /** MRP 建议行 ID：传入后转单成功会回写已转单标记 */
  suggestionId?: string
  materialId: string
  qty: number
  planStart?: string
  planEnd?: string
  remark?: string
}

/** 生产建议转工单结果 */
export interface MrpToWorkOrderVO {
  workOrderId: string
  woNo: string
}

/** 批量转生产工单参数：每条建议生成一张工单，数量取建议数量 */
export interface MrpBatchWorkOrderParams {
  suggestionIds: string[]
  planStart?: string
  planEnd?: string
  remark?: string
}

/** 批量转采购单明细行：数量、单价、税率可在弹窗内调整 */
export interface MrpBatchPurchaseLine {
  suggestionId: string
  materialId: string
  qty: number
  price: number
  taxRate: number
}

/** 批量转采购单参数：多条采购建议合并为一张采购订单 */
export interface MrpBatchPurchaseParams {
  supplierId: string
  orderDate: string
  expectDate?: string | null
  remark?: string
  lines: MrpBatchPurchaseLine[]
}

/** 批量转单的单条结果 */
export interface MrpBatchItemVO {
  suggestionId: string
  materialCode: string
  materialName: string
  success: boolean
  docNo: string
  message: string
}

/** 批量转单结果：转工单允许部分成功，转采购单整批成功或整批失败 */
export interface MrpBatchResultVO {
  successCount: number
  failCount: number
  docNo: string
  items: MrpBatchItemVO[]
}

/** 按供应商分组转采购单参数：供应商、单价、税率取 MRP 建议回填值 */
export interface MrpSupplierBatchPurchaseParams {
  suggestionIds: string[]
  orderDate: string
  expectDate?: string | null
  remark?: string
}

/** 单个供应商分组的转单结果 */
export interface MrpSupplierGroupVO {
  supplierId: string
  supplierName: string
  success: boolean
  docNo: string
  message: string
  items: MrpBatchItemVO[]
}

/** 按供应商分组转采购单结果：每个供应商独立事务，允许部分成功 */
export interface MrpSupplierBatchResultVO {
  groupCount: number
  successGroupCount: number
  failGroupCount: number
  successCount: number
  failCount: number
  groups: MrpSupplierGroupVO[]
}

/** 执行 MRP 运算（结果落表，返回批次号与建议明细） */
export function runMrp(data: MrpRunParams) {
  return request.post<unknown, MrpResultVO>('/production/mrp/run', data)
}

/** 分页查询 MRP 运算历史 */
export function pageMrpRun(params: MrpRunQuery) {
  return request.get<unknown, PageResult<MrpRunVO>>('/production/mrp/run/page', { params })
}

/** 查询 MRP 运算详情（含建议明细与转单状态） */
export function getMrpRunDetail(id: string) {
  return request.get<unknown, MrpRunVO>(`/production/mrp/run/${id}`)
}

/** 生产建议一键转生产工单草稿：用料由后端按 BOM 自动展开，并回写转单标记 */
export function mrpToWorkOrder(data: MrpToWorkOrderParams) {
  return request.post<unknown, MrpToWorkOrderVO>('/production/mrp/to-work-order', data)
}

/** 采购建议转单回写：采购订单创建成功后把订单号回写到建议行，标记已转单 */
export function markMrpConverted(id: string, docNo: string) {
  return request.put<unknown, void>(`/production/mrp/suggestion/${id}/converted`, { docNo })
}

/** 批量转生产工单：每条建议生成一张工单，逐条独立事务，允许部分成功 */
export function mrpBatchToWorkOrder(data: MrpBatchWorkOrderParams) {
  return request.post<unknown, MrpBatchResultVO>('/production/mrp/batch-to-work-order', data)
}

/** 批量转采购订单：多条采购建议合并为一张采购订单，整批成功或整批失败 */
export function mrpBatchToPurchaseOrder(data: MrpBatchPurchaseParams) {
  return request.post<unknown, MrpBatchResultVO>('/production/mrp/batch-to-purchase-order', data)
}

/** 按供应商分组批量转采购单：同一供应商的建议合并为一张采购订单，每个供应商独立事务 */
export function mrpBatchToPurchaseOrderBySupplier(data: MrpSupplierBatchPurchaseParams) {
  return request.post<unknown, MrpSupplierBatchResultVO>(
    '/production/mrp/batch-to-purchase-order-by-supplier',
    data
  )
}
