import request from '@/utils/request'
import type { PageResult } from '@/api/platform'

// ==================== 库存余额 / 台账 ====================

/** 库存余额；所有 Long 型主键由后端序列化为字符串 */
export interface StockVO {
  id: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  warehouseId: string
  warehouseCode: string
  warehouseName: string
  locationId: string
  locationCode: string
  locationName: string
  qtyOnHand: number
  qtyLocked: number
  availableQty: number
  avgCost: number
  stockAmount: number
  version: number
  updateTime: string
}

/** 库存台账流水 */
export interface StockTxnVO {
  id: string
  txnNo: string
  bizType: number
  bizTypeName: string
  bizDocNo: string
  lineNo: number
  direction: number
  directionName: string
  qty: number
  qtyBefore: number
  qtyAfter: number
  unitCost: number
  amount: number
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  warehouseId: string
  warehouseName: string
  locationId: string
  locationCode: string
  locationName: string
  operator: string
  remark: string
  createTime: string
}

/** 业务类型字典：与库存服务过账时写入的 biz_type 一致 */
export const STOCK_BIZ_TYPES: Record<number, string> = {
  1: '采购入库',
  2: '销售出库',
  3: '生产领料',
  4: '生产入库',
  5: '盘点调整'
}

/** 出入方向字典 */
export const STOCK_DIRECTIONS: Record<number, string> = {
  1: '入库',
  2: '出库'
}

/** 库存余额分页查询 */
export function pageStock(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<StockVO>>('/inventory/stock/page', { params })
}

/** 库存台账分页查询 */
export function pageStockTxn(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<StockTxnVO>>('/inventory/txn/page', { params })
}

// ==================== 库存预占 ====================

/** 库存预占记录：回答「谁占用了库存」 */
export interface ReservationVO {
  id: string
  bizType: number
  bizTypeName: string
  bizDocNo: string
  lineNo: number
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  warehouseId: string
  warehouseCode: string
  warehouseName: string
  /** 剩余预占量：出库核销时递减，归 0 即已核销 */
  qty: number
  status: number
  statusName: string
  expireTime: string
  confirmTime: string | null
  createTime: string
}

/** 预占状态字典：0 生效中 / 1 已核销 / 2 已释放 */
export const RESERVATION_STATUS = {
  0: { label: '生效中', type: 'warning' },
  1: { label: '已核销', type: 'success' },
  2: { label: '已释放', type: 'info' }
} as const

/** 库存预占分页查询 */
export function pageReservation(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<ReservationVO>>('/inventory/reservation/page', { params })
}
