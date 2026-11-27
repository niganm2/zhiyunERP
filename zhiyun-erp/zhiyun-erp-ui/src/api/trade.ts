import request from '@/utils/request'
import type { PageResult } from './platform'

// ==================== 采购订单 ====================

/** 采购订单状态：0 草稿 / 1 已审核 / 2 部分入库 / 3 已完成 / 4 已关闭 */
export const PUR_ORDER_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '已审核', type: 'primary' },
  2: { label: '部分入库', type: 'warning' },
  3: { label: '已完成', type: 'success' },
  4: { label: '已关闭', type: 'danger' }
} as const

/** 采购订单明细行（仅详情接口返回） */
export interface PurOrderLineVO {
  id: string
  orderId: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  qty: number
  price: number
  taxRate: number
  amount: number
  receivedQty: number
  lineNo: number
}

/** 采购订单头部；列表接口 lines 为 null，详情接口才返回明细 */
export interface PurOrderVO {
  id: string
  orderNo: string
  supplierId: string
  supplierCode: string
  supplierName: string
  orderDate: string
  expectDate: string | null
  totalQty: number
  totalAmount: number
  status: number
  remark: string
  lineCount: number
  createTime: string
  lines: PurOrderLineVO[] | null
}

/** 明细入参：行金额由后端计算（qty × price），前端不传 */
export interface PurOrderLineSavePayload {
  materialId: string
  qty: number
  price: number
  taxRate: number
}

/** 新增/修改入参：修改时带 id，明细全量提交；合计金额后端汇总，前端不传 */
export interface PurOrderSavePayload {
  id?: string
  supplierId: string
  orderDate: string
  expectDate?: string | null
  remark?: string
  lines: PurOrderLineSavePayload[]
}

/** 采购订单分页查询 */
export function pagePurOrder(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<PurOrderVO>>('/trade/purchase/order/page', { params })
}

/** 采购订单详情（含明细行） */
export function getPurOrderDetail(id: string) {
  return request.get<unknown, PurOrderVO>(`/trade/purchase/order/${id}`)
}

/** 新增采购订单，返回主键（字符串） */
export function createPurOrder(data: PurOrderSavePayload) {
  return request.post<unknown, string>('/trade/purchase/order', data)
}

/** 修改采购订单（仅草稿可改，明细全量替换） */
export function updatePurOrder(data: PurOrderSavePayload) {
  return request.put<unknown, void>('/trade/purchase/order', data)
}

/** 审核：草稿 → 已审核，审核后明细锁定 */
export function auditPurOrder(id: string) {
  return request.put<unknown, void>(`/trade/purchase/order/${id}/audit`)
}

/** 关闭：已审核 / 部分入库 → 已关闭 */
export function closePurOrder(id: string) {
  return request.put<unknown, void>(`/trade/purchase/order/${id}/close`)
}

/** 删除采购订单（仅草稿可删） */
export function deletePurOrder(id: string) {
  return request.delete<unknown, void>(`/trade/purchase/order/${id}`)
}

// ==================== 采购入库 ====================

/** 采购入库单状态：0 草稿 / 1 已入库（终态） */
export const PUR_INBOUND_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '已入库', type: 'success' }
} as const

/** 入库明细行（详情接口返回） */
export interface PurInboundLineVO {
  id: string
  inboundId: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  qty: number
  price: number
  amount: number
  sourceLineId: string
  locationId: string
  locationCode: string
  locationName: string
  lineNo: number
}

/** 入库单头部；列表接口 lines 为 null，详情接口才返回明细 */
export interface PurInboundVO {
  id: string
  inboundNo: string
  sourceDocNo: string
  sourceOrderId: string | null
  supplierId: string
  supplierCode: string
  supplierName: string
  warehouseId: string
  warehouseCode: string
  warehouseName: string
  inboundDate: string
  totalQty: number
  totalAmount: number
  status: number
  remark: string
  lineCount: number
  createTime: string
  lines: PurInboundLineVO[] | null
}

/** 明细入参：行金额由后端计算，货位可不传（不指定货位） */
export interface PurInboundLineSavePayload {
  sourceLineId: string
  materialId: string
  qty: number
  price: number
  locationId?: string
}

/** 新增/修改入参：供应商与来源单号由后端按采购订单补齐，合计由后端汇总 */
export interface PurInboundSavePayload {
  id?: string
  sourceOrderId: string
  warehouseId: string
  inboundDate: string
  remark?: string
  lines: PurInboundLineSavePayload[]
}

/** 采购入库单分页查询 */
export function pagePurInbound(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<PurInboundVO>>('/trade/purchase/inbound/page', { params })
}

/** 入库单详情（含明细行） */
export function getPurInboundDetail(id: string) {
  return request.get<unknown, PurInboundVO>(`/trade/purchase/inbound/${id}`)
}

/** 选单生成草稿：从已审核采购订单带入剩余可入库明细，返回入库单主键 */
export function createPurInboundFromOrder(orderId: string, warehouseId: string, inboundDate?: string) {
  return request.post<unknown, string>(`/trade/purchase/inbound/from-order/${orderId}`, null, {
    params: { warehouseId, inboundDate }
  })
}

/** 新增入库单草稿，返回主键 */
export function createPurInbound(data: PurInboundSavePayload) {
  return request.post<unknown, string>('/trade/purchase/inbound', data)
}

/** 修改入库单（仅草稿可改，明细全量替换） */
export function updatePurInbound(data: PurInboundSavePayload) {
  return request.put<unknown, void>('/trade/purchase/inbound', data)
}

/** 审核入库：回写采购订单已入库数量 + 库存过账，不可撤销 */
export function auditPurInbound(id: string) {
  return request.put<unknown, void>(`/trade/purchase/inbound/${id}/audit`)
}

/** 删除入库单（仅草稿可删） */
export function deletePurInbound(id: string) {
  return request.delete<unknown, void>(`/trade/purchase/inbound/${id}`)
}

// ==================== 销售订单 ====================

/** 销售订单状态：0 草稿 / 1 已审核 / 2 部分出库 / 3 已完成 / 4 已关闭 */
export const SAL_ORDER_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '已审核', type: 'primary' },
  2: { label: '部分出库', type: 'warning' },
  3: { label: '已完成', type: 'success' },
  4: { label: '已关闭', type: 'danger' }
} as const

/** 销售订单明细行（仅详情接口返回） */
export interface SalOrderLineVO {
  id: string
  orderId: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  qty: number
  price: number
  taxRate: number
  amount: number
  shippedQty: number
  lineNo: number
}

/** 销售订单头部；列表接口 lines 为 null，详情接口才返回明细 */
export interface SalOrderVO {
  id: string
  orderNo: string
  customerId: string
  customerCode: string
  customerName: string
  orderDate: string
  deliveryDate: string | null
  warehouseId: string
  warehouseName: string
  totalQty: number
  totalAmount: number
  creditCheckFlag: number
  status: number
  remark: string
  lineCount: number
  createTime: string
  lines: SalOrderLineVO[] | null
}

/** 明细入参：行金额由后端计算（qty × price），前端不传 */
export interface SalOrderLineSavePayload {
  materialId: string
  qty: number
  price: number
  taxRate: number
}

/** 新增/修改入参：修改时带 id，明细全量提交；合计金额后端汇总，前端不传 */
export interface SalOrderSavePayload {
  id?: string
  customerId: string
  orderDate: string
  deliveryDate?: string
  remark?: string
  lines: SalOrderLineSavePayload[]
}

/** 销售订单分页查询 */
export function pageSalOrder(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<SalOrderVO>>('/trade/sales/order/page', { params })
}

/** 销售订单详情（含明细） */
export function getSalOrderDetail(id: string) {
  return request.get<unknown, SalOrderVO>(`/trade/sales/order/${id}`)
}

/** 新增销售订单，返回主键（字符串） */
export function createSalOrder(data: SalOrderSavePayload) {
  return request.post<unknown, string>('/trade/sales/order', data)
}

/** 修改销售订单（明细全量替换） */
export function updateSalOrder(data: SalOrderSavePayload) {
  return request.put<unknown, void>('/trade/sales/order', data)
}

/** 审核销售订单：信用额度校验 + 按发货仓库做库存预占，超额或库存不足会 409 拒绝 */
export function auditSalOrder(id: string, warehouseId: string) {
  return request.put<unknown, void>(`/trade/sales/order/${id}/audit`, null, {
    params: { warehouseId }
  })
}

/** 关闭销售订单：按订单发货仓库整单释放剩余库存预占 */
export function closeSalOrder(id: string) {
  return request.put<unknown, void>(`/trade/sales/order/${id}/close`)
}

/** 删除销售订单（仅草稿可删） */
export function deleteSalOrder(id: string) {
  return request.delete<unknown, void>(`/trade/sales/order/${id}`)
}

// ==================== 销售出库单 ====================

/** 出库单状态：0 草稿 / 1 已出库（终态） */
export const SAL_OUTBOUND_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '已出库', type: 'success' }
} as const

/** 出库单明细行（仅详情接口返回） */
export interface SalOutboundLineVO {
  id: string
  outboundId: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  qty: number
  price: number
  costPrice: number
  amount: number
  sourceLineId: string
  locationId: string
  locationCode: string
  locationName: string
  lineNo: number
}

/** 出库单头部；列表接口 lines 为 null，详情接口才返回明细 */
export interface SalOutboundVO {
  id: string
  outboundNo: string
  sourceDocNo: string
  sourceOrderId: string | null
  customerId: string
  customerCode: string
  customerName: string
  warehouseId: string
  warehouseCode: string
  warehouseName: string
  outboundDate: string
  totalQty: number
  totalAmount: number
  totalCost: number
  status: number
  remark: string
  lineCount: number
  createTime: string
  lines: SalOutboundLineVO[] | null
}

/** 出库明细入参：行金额与成本价由后端计算 */
export interface SalOutboundLineSavePayload {
  sourceLineId: string
  materialId: string
  qty: number
  price: number
  locationId?: string
}

/** 新增/修改出库单入参：修改时带 id，明细全量提交 */
export interface SalOutboundSavePayload {
  id?: string
  sourceOrderId: string
  warehouseId: string
  outboundDate: string
  remark?: string
  lines: SalOutboundLineSavePayload[]
}

/** 出库单分页查询 */
export function pageSalOutbound(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<SalOutboundVO>>('/trade/sales/outbound/page', { params })
}

/** 出库单详情（含明细，sourceOrderId 已按来源单号反查回填） */
export function getSalOutboundDetail(id: string) {
  return request.get<unknown, SalOutboundVO>(`/trade/sales/outbound/${id}`)
}

/** 选单生成出库草稿：从已审核销售订单带出剩余可出库明细，返回出库单主键 */
export function createSalOutboundFromOrder(orderId: string, warehouseId: string) {
  return request.post<unknown, string>(`/trade/sales/outbound/from-order/${orderId}`, null, {
    params: { warehouseId }
  })
}

/** 修改出库单（明细全量替换，仅草稿） */
export function updateSalOutbound(data: SalOutboundSavePayload) {
  return request.put<unknown, void>('/trade/sales/outbound', data)
}

/** 审核出库：扣减库存、回写订单已出库数量与成本，不可撤销 */
export function auditSalOutbound(id: string) {
  return request.put<unknown, void>(`/trade/sales/outbound/${id}/audit`)
}

/** 删除出库单（仅草稿可删） */
export function deleteSalOutbound(id: string) {
  return request.delete<unknown, void>(`/trade/sales/outbound/${id}`)
}

// ==================== 财务 · 收付款单 ====================

/** 收付款单状态：0 草稿 / 1 已确认 / 2 已核销 / 3 已作废 */
export const SETTLEMENT_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '已确认', type: 'primary' },
  2: { label: '已核销', type: 'success' },
  3: { label: '已作废', type: 'danger' }
} as const

/** 结算类型 */
export const SETTLE_TYPE = {
  1: { label: '收款', type: 'success' },
  2: { label: '付款', type: 'warning' }
} as const

/** 收付款单 VO */
export interface FinSettlementVO {
  id: string
  settleNo: string
  settleType: number
  partnerId: string
  settleDate: string
  amount: number
  method: string
  status: number
  remark: string
  createTime: string
  updateTime: string
}

/** 收付款单新增 / 修改入参 */
export interface FinSettlementSavePayload {
  id?: string
  settleType: number
  partnerId: string
  settleDate: string
  amount: number
  method?: string
  remark?: string
}

/** 收付款单分页查询 */
export function pageSettlement(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<FinSettlementVO>>('/trade/finance/settlement/page', { params })
}

/** 收付款单详情 */
export function getSettlementDetail(id: string) {
  return request.get<unknown, FinSettlementVO>(`/trade/finance/settlement/${id}`)
}

/** 新增收付款单，返回主键 */
export function createSettlement(data: FinSettlementSavePayload) {
  return request.post<unknown, string>('/trade/finance/settlement', data)
}

/** 修改收付款单（仅草稿） */
export function updateSettlement(data: FinSettlementSavePayload) {
  return request.put<unknown, void>('/trade/finance/settlement', data)
}

/** 确认收付款单 */
export function confirmSettlement(id: string) {
  return request.put<unknown, void>(`/trade/finance/settlement/${id}/confirm`)
}

/** 作废收付款单 */
export function cancelSettlement(id: string) {
  return request.put<unknown, void>(`/trade/finance/settlement/${id}/cancel`)
}

/** 删除收付款单（仅草稿） */
export function deleteSettlement(id: string) {
  return request.delete<unknown, void>(`/trade/finance/settlement/${id}`)
}

// ==================== 财务 · 应收单 ====================

/** 应收单状态：0 未收款 / 1 部分收款 / 2 已收清 / 3 已作废 */
export const RECEIVABLE_STATUS = {
  0: { label: '未收款', type: 'info' },
  1: { label: '部分收款', type: 'warning' },
  2: { label: '已收清', type: 'success' },
  3: { label: '已作废', type: 'danger' }
} as const

/** 应收单 VO */
export interface FinReceivableVO {
  id: string
  arNo: string
  invoiceId: string
  sourceDocNo: string
  customerId: string
  amount: number
  receivedAmount: number
  dueDate: string
  status: number
  balanceAmount: number
  createTime: string
  updateTime: string
}

/** 应收单新增 / 修改入参 */
export interface FinReceivableSavePayload {
  id?: string
  arNo?: string
  invoiceId?: string | null
  sourceDocNo?: string
  customerId: string
  amount: number
  dueDate?: string
}

/** 应收单分页查询 */
export function pageReceivable(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<FinReceivableVO>>('/trade/finance/receivable/page', { params })
}

/** 应收单详情 */
export function getReceivableDetail(id: string) {
  return request.get<unknown, FinReceivableVO>(`/trade/finance/receivable/${id}`)
}

/** 查询所有未收清应收（核销下拉用） */
export function listUnreceived() {
  return request.get<unknown, FinReceivableVO[]>('/trade/finance/receivable/unreceived')
}

/** 新增应收单 */
export function createReceivable(data: FinReceivableSavePayload) {
  return request.post<unknown, string>('/trade/finance/receivable', data)
}

/** 修改应收单（仅未收款） */
export function updateReceivable(data: FinReceivableSavePayload) {
  return request.put<unknown, void>('/trade/finance/receivable', data)
}

/** 作废应收单 */
export function voidReceivable(id: string) {
  return request.put<unknown, void>(`/trade/finance/receivable/${id}/void`)
}

/** 删除应收单（仅未收款） */
export function deleteReceivable(id: string) {
  return request.delete<unknown, void>(`/trade/finance/receivable/${id}`)
}

// ==================== 财务 · 应付单 ====================

/** 应付单状态：0 未付款 / 1 部分付款 / 2 已付清 / 3 已作废 */
export const PAYABLE_STATUS = {
  0: { label: '未付款', type: 'info' },
  1: { label: '部分付款', type: 'warning' },
  2: { label: '已付清', type: 'success' },
  3: { label: '已作废', type: 'danger' }
} as const

/** 应付单 VO */
export interface FinPayableVO {
  id: string
  apNo: string
  invoiceId: string
  sourceDocNo: string
  supplierId: string
  amount: number
  paidAmount: number
  dueDate: string
  status: number
  balanceAmount: number
  createTime: string
  updateTime: string
}

/** 应付单新增 / 修改入参 */
export interface FinPayableSavePayload {
  id?: string
  apNo?: string
  invoiceId?: string | null
  sourceDocNo?: string
  supplierId: string
  amount: number
  dueDate?: string
}

/** 应付单分页查询 */
export function pagePayable(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<FinPayableVO>>('/trade/finance/payable/page', { params })
}

/** 应付单详情 */
export function getPayableDetail(id: string) {
  return request.get<unknown, FinPayableVO>(`/trade/finance/payable/${id}`)
}

/** 查询所有未付清应付（核销下拉用） */
export function listUnpaid() {
  return request.get<unknown, FinPayableVO[]>('/trade/finance/payable/unpaid')
}

/** 新增应付单 */
export function createPayable(data: FinPayableSavePayload) {
  return request.post<unknown, string>('/trade/finance/payable', data)
}

/** 修改应付单（仅未付款） */
export function updatePayable(data: FinPayableSavePayload) {
  return request.put<unknown, void>('/trade/finance/payable', data)
}

/** 作废应付单 */
export function voidPayable(id: string) {
  return request.put<unknown, void>(`/trade/finance/payable/${id}/void`)
}

/** 删除应付单（仅未付款） */
export function deletePayable(id: string) {
  return request.delete<unknown, void>(`/trade/finance/payable/${id}`)
}

// ==================== 财务 · 发票 ====================

/** 发票状态：0 草稿 / 1 待审核 / 2 已审核 / 3 已核销 / 4 已作废 */
export const INVOICE_STATUS = {
  0: { label: '草稿', type: 'info' },
  1: { label: '待审核', type: 'warning' },
  2: { label: '已审核', type: 'primary' },
  3: { label: '已核销', type: 'success' },
  4: { label: '已作废', type: 'danger' }
} as const

/** 发票类型 */
export const INVOICE_TYPE = {
  1: { label: '采购发票', type: 'warning' },
  2: { label: '销售发票', type: 'primary' }
} as const

/** 发票 VO */
export interface FinInvoiceVO {
  id: string
  invoiceNo: string
  invoiceType: number
  sourceDocNo: string
  partnerId: string
  invoiceDate: string
  amount: number
  taxAmount: number
  totalAmount: number
  status: number
  remark: string
  createTime: string
  updateTime: string
}

/** 发票新增 / 修改入参 */
export interface FinInvoiceSavePayload {
  id?: string
  invoiceNo?: string
  invoiceType: number
  sourceDocNo?: string
  partnerId: string
  invoiceDate: string
  amount: number
  taxAmount?: number
  totalAmount?: number
  remark?: string
}

/** 发票分页查询 */
export function pageInvoice(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<FinInvoiceVO>>('/trade/finance/invoice/page', { params })
}

/** 发票详情 */
export function getInvoiceDetail(id: string) {
  return request.get<unknown, FinInvoiceVO>(`/trade/finance/invoice/${id}`)
}

/** 新增发票 */
export function createInvoice(data: FinInvoiceSavePayload) {
  return request.post<unknown, string>('/trade/finance/invoice', data)
}

/** 修改发票（仅草稿/待审核） */
export function updateInvoice(data: FinInvoiceSavePayload) {
  return request.put<unknown, void>('/trade/finance/invoice', data)
}

/** 审核发票 */
export function auditInvoice(id: string) {
  return request.put<unknown, void>(`/trade/finance/invoice/${id}/audit`)
}

/** 作废发票 */
export function voidInvoice(id: string) {
  return request.put<unknown, void>(`/trade/finance/invoice/${id}/void`)
}

/** 删除发票（仅草稿） */
export function deleteInvoice(id: string) {
  return request.delete<unknown, void>(`/trade/finance/invoice/${id}`)
}

// ==================== 财务 · 核销 ====================

/** 核销状态：1 已核销 / 2 已反核销 */
export const WRITEOFF_STATUS = {
  1: { label: '已核销', type: 'success' },
  2: { label: '已反核销', type: 'info' }
} as const

/** 核销对象类型 */
export const WRITEOFF_TARGET_TYPE = {
  1: { label: '应收', type: 'primary' },
  2: { label: '应付', type: 'warning' }
} as const

/** 核销明细 VO */
export interface FinWriteOffLineVO {
  id: string
  targetId: string
  targetNo: string
  amount: number
  lineNo: number
}

/** 核销单 VO */
export interface FinWriteOffVO {
  id: string
  writeOffNo: string
  settleId: string
  settleNo: string
  targetType: number
  partnerId: string
  amount: number
  writeOffDate: string
  status: number
  createTime: string
  updateTime: string
  lines?: FinWriteOffLineVO[]
}

/** 核销明细入参 */
export interface FinWriteOffLineSavePayload {
  targetId: string
  amount: number
}

/** 核销单入参 */
export interface FinWriteOffSavePayload {
  id?: string
  settleId: string
  targetType: number
  partnerId: string
  writeOffDate: string
  amount: number
  lines: FinWriteOffLineSavePayload[]
}

/** 核销单分页查询 */
export function pageWriteOff(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<FinWriteOffVO>>('/trade/finance/writeoff/page', { params })
}

/** 核销单详情（含明细） */
export function getWriteOffDetail(id: string) {
  return request.get<unknown, FinWriteOffVO>(`/trade/finance/writeoff/${id}`)
}

/** 执行核销 */
export function createWriteOff(data: FinWriteOffSavePayload) {
  return request.post<unknown, string>('/trade/finance/writeoff', data)
}

/** 反核销 */
export function reverseWriteOff(id: string) {
  return request.delete<unknown, void>(`/trade/finance/writeoff/${id}`)
}
