import request from '@/utils/request'

export interface LoginForm {
  username: string
  password: string
}

export interface LoginResult {
  token: string
  /** 令牌请求头名称，后端返回 erp-token */
  tokenName: string
  userId: string
  username: string
  nickname: string
  roles: string[]
  permissions: string[]
}

/** 与后端 PageResult 对应；计数字段是数字（后端用 int 避免 Long 转字符串） */
export interface PageResult<T> {
  total: number
  pageNo: number
  pageSize: number
  records: T[]
}

/** 物料展示对象；所有 Long 型主键由后端序列化为字符串 */
export interface MaterialVO {
  id: string
  materialCode: string
  materialName: string
  categoryId: string
  categoryName: string
  unitId: string
  unitName: string
  materialType: number
  spec: string
  safetyStock: number
  avgCost: number
  standardCost: number
  status: number
  version: number
  remark: string
  createTime: string
  updateTime: string
}

/** 物料分类树节点 */
export interface CategoryNode {
  id: string
  parentId: string
  categoryCode: string
  categoryName: string
  sort: number
  status: number
  children?: CategoryNode[]
}

/** 分类新增/修改入参 */
export interface CategorySavePayload {
  id?: string
  parentId?: string
  categoryCode: string
  categoryName: string
  sort?: number
  status?: number
}

/** 计量单位 */
export interface UnitVO {
  id: string
  unitCode: string
  unitName: string
  qtyScale: number
  status: number
}

/**
 * 物料新增/修改入参。
 * 修改时必须带 id 与 version（乐观锁），新增时这两个字段传 undefined 即可（不会被序列化）。
 */
export interface MaterialSavePayload {
  id?: string
  version?: number
  materialCode: string
  materialName: string
  categoryId: string
  unitId: string
  materialType: number
  spec?: string
  safetyStock?: number
  standardCost?: number
  status?: number
  remark?: string
}

/** 登录（erp-platform /api/platform/auth/login） */
export function login(data: LoginForm) {
  return request.post<unknown, LoginResult>('/platform/auth/login', data)
}

/** 退出登录：注销服务端令牌 */
export function logout() {
  return request.post<unknown, void>('/platform/auth/logout')
}

/** 当前登录用户的菜单树（用于动态路由） */
export function getMenuRoutes() {
  return request.get<unknown, unknown[]>('/platform/menu/routes')
}

/** 物料分页查询 */
export function pageMaterial(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<MaterialVO>>('/platform/material/page', { params })
}

/** 物料分类树 */
export function getCategoryTree() {
  return request.get<unknown, CategoryNode[]>('/platform/material/category/tree')
}

/** 启用单位列表 */
export function listUnits() {
  return request.get<unknown, UnitVO[]>('/platform/unit/list')
}

/** 新增物料，返回新主键（字符串） */
export function createMaterial(data: MaterialSavePayload) {
  return request.post<unknown, string>('/platform/material', data)
}

/** 修改物料（需带 id + version） */
export function updateMaterial(data: MaterialSavePayload) {
  return request.put<unknown, void>('/platform/material', data)
}

/** 启用 / 停用：status=1 启用，status=0 停用 */
export function changeMaterialStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/material/${id}/status`, null, { params: { status } })
}

/** 逻辑删除物料 */
export function deleteMaterial(id: string) {
  return request.delete<unknown, void>(`/platform/material/${id}`)
}

/** 物料下拉选项（选料、BOM 子件选择用） */
export interface MaterialOptionVO {
  id: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
}

/** 启用物料精简列表 */
export function listMaterialOptions() {
  return request.get<unknown, MaterialOptionVO[]>('/platform/material/options')
}

// ==================== BOM ====================

/** BOM 明细行 */
export interface BomLineVO {
  id: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  qtyPer: number
  lossRate: number
  lineNo: number
  remark: string
}

/** BOM 展示对象；列表接口 lines 为 null，详情接口才返回明细 */
export interface BomVO {
  id: string
  bomCode: string
  materialId: string
  materialCode: string
  materialName: string
  unitName: string
  bomVersion: string
  effectiveDate: string
  status: number
  remark: string
  lineCount: number
  lines: BomLineVO[] | null
  createTime: string
  updateTime: string
}

/** BOM 明细入参 */
export interface BomLineSavePayload {
  materialId: string
  qtyPer: number
  lossRate?: number
  lineNo?: number
  remark?: string
}

/** BOM 新增/修改入参，修改时需带 id，明细全量提交 */
export interface BomSavePayload {
  id?: string
  bomCode: string
  materialId: string
  bomVersion?: string
  effectiveDate: string
  status?: number
  remark?: string
  lines: BomLineSavePayload[]
}

/** BOM 分页查询 */
export function pageBom(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<BomVO>>('/platform/bom/page', { params })
}

/** BOM 详情（含明细） */
export function getBomDetail(id: string) {
  return request.get<unknown, BomVO>(`/platform/bom/${id}`)
}

/** 新增 BOM，返回主键 */
export function createBom(data: BomSavePayload) {
  return request.post<unknown, string>('/platform/bom', data)
}

/** 修改 BOM（明细全量替换） */
export function updateBom(data: BomSavePayload) {
  return request.put<unknown, void>('/platform/bom', data)
}

/** 启用 / 停用 BOM */
export function changeBomStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/bom/${id}/status`, null, { params: { status } })
}

/** 删除 BOM */
export function deleteBom(id: string) {
  return request.delete<unknown, void>(`/platform/bom/${id}`)
}

// ==================== 分类管理 ====================

/** 分类树（含停用分类，管理页用） */
export function getCategoryManageTree() {
  return request.get<unknown, CategoryNode[]>('/platform/category/tree')
}

/** 新增分类，返回主键 */
export function createCategory(data: CategorySavePayload) {
  return request.post<unknown, string>('/platform/category', data)
}

/** 修改分类 */
export function updateCategory(data: CategorySavePayload) {
  return request.put<unknown, void>('/platform/category', data)
}

/** 删除分类（有下级或物料引用时会被拒绝） */
export function deleteCategory(id: string) {
  return request.delete<unknown, void>(`/platform/category/${id}`)
}

/** 启用 / 停用分类 */
export function changeCategoryStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/category/${id}/status`, null, { params: { status } })
}

// ==================== 单位管理 ====================

/** 单位新增/修改入参 */
export interface UnitSavePayload {
  id?: string
  unitCode: string
  unitName: string
  qtyScale: number
  status?: number
}

/** 单位分页 */
export function pageUnit(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<UnitVO>>('/platform/unit/page', { params })
}

/** 新增单位，返回主键 */
export function createUnit(data: UnitSavePayload) {
  return request.post<unknown, string>('/platform/unit', data)
}

/** 修改单位 */
export function updateUnit(data: UnitSavePayload) {
  return request.put<unknown, void>('/platform/unit', data)
}

/** 删除单位（被物料引用时会被拒绝） */
export function deleteUnit(id: string) {
  return request.delete<unknown, void>(`/platform/unit/${id}`)
}

/** 启用 / 停用单位 */
export function changeUnitStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/unit/${id}/status`, null, { params: { status } })
}

// ==================== 供应商 ====================

/** 供应商下拉选项（采购订单选供应商用）；status 恒为 1（后端只返回启用） */
export interface SupplierOptionVO {
  id: string
  supplierCode: string
  supplierName: string
  contact: string
  phone: string
  paymentTerm: number
  status: number
}

/** 启用供应商精简列表 */
export function listSupplierOptions() {
  return request.get<unknown, SupplierOptionVO[]>('/platform/supplier/options')
}

/** 供应商档案展示对象 */
export interface SupplierVO {
  id: string
  supplierCode: string
  supplierName: string
  contact: string
  phone: string
  address: string
  taxNo: string
  paymentTerm: number
  status: number
  createTime: string
  updateTime: string
}

/** 供应商新增/修改入参；修改时需带 id */
export interface SupplierSavePayload {
  id?: string
  supplierCode: string
  supplierName: string
  contact?: string
  phone?: string
  address?: string
  taxNo?: string
  paymentTerm: number
  status?: number
}

/** 供应商分页查询 */
export function pageSupplier(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<SupplierVO>>('/platform/supplier/page', { params })
}

/** 新增供应商，返回主键（字符串） */
export function createSupplier(data: SupplierSavePayload) {
  return request.post<unknown, string>('/platform/supplier', data)
}

/** 修改供应商 */
export function updateSupplier(data: SupplierSavePayload) {
  return request.put<unknown, void>('/platform/supplier', data)
}

/** 启用 / 停用供应商：status=1 启用，status=0 停用 */
export function changeSupplierStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/supplier/${id}/status`, null, { params: { status } })
}

/** 逻辑删除供应商（存在价格记录时会被拒绝） */
export function deleteSupplier(id: string) {
  return request.delete<unknown, void>(`/platform/supplier/${id}`)
}

// ==================== 供应商价格 ====================

/** 供应商价格展示对象；已补充供应商、物料、单位名称 */
export interface SupplierPriceVO {
  id: string
  supplierId: string
  supplierCode: string
  supplierName: string
  materialId: string
  materialCode: string
  materialName: string
  spec: string
  unitName: string
  price: number
  taxRate: number
  effectiveDate: string
  expireDate: string | null
  status: number
  createTime: string
  updateTime: string
}

/** 供应商价格新增/修改入参；修改时需带 id */
export interface SupplierPriceSavePayload {
  id?: string
  supplierId: string
  materialId: string
  price: number
  taxRate: number
  effectiveDate: string
  expireDate?: string | null
  status?: number
}

/** 供应商价格分页查询 */
export function pageSupplierPrice(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<SupplierPriceVO>>('/platform/supplier-price/page', { params })
}

/** 新增供应商价格，返回主键（字符串） */
export function createSupplierPrice(data: SupplierPriceSavePayload) {
  return request.post<unknown, string>('/platform/supplier-price', data)
}

/** 修改供应商价格 */
export function updateSupplierPrice(data: SupplierPriceSavePayload) {
  return request.put<unknown, void>('/platform/supplier-price', data)
}

/** 启用 / 停用供应商价格：status=1 启用，status=0 停用 */
export function changeSupplierPriceStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/supplier-price/${id}/status`, null, { params: { status } })
}

/** 删除供应商价格 */
export function deleteSupplierPrice(id: string) {
  return request.delete<unknown, void>(`/platform/supplier-price/${id}`)
}

/** 精确匹配供应商对物料在指定日期的有效价格；查不到返回 null（采购订单自动带价用） */
export function matchSupplierPrice(params: { supplierId: string; materialId: string; date?: string }) {
  return request.get<unknown, SupplierPriceVO | null>('/platform/supplier-price/match', { params })
}

// ==================== 仓库 / 货位 ====================

/** 仓库下拉选项；status 恒为 1（后端只返回启用仓库） */
export interface WarehouseOptionVO {
  id: string
  warehouseCode: string
  warehouseName: string
  address: string
  manager: string
  status: number
}

/** 启用仓库精简列表（采购入库选择收货仓库用） */
export function listWarehouseOptions() {
  return request.get<unknown, WarehouseOptionVO[]>('/platform/warehouse/options')
}

/** 货位下拉选项；warehouseId 用于关联仓库 */
export interface LocationOptionVO {
  id: string
  warehouseId: string
  locationCode: string
  locationName: string
  status: number
}

/** 启用货位列表；传 warehouseId 时只返回该仓库下的货位 */
export function listLocationOptions(warehouseId?: string) {
  return request.get<unknown, LocationOptionVO[]>('/platform/location/options', {
    params: warehouseId ? { warehouseId } : {}
  })
}

// ==================== 客户 ====================

/** 客户下拉选项；creditLimit 用于销售订单审核时前端预估提示，真正的校验在后端 */
export interface CustomerOptionVO {
  id: string
  customerCode: string
  customerName: string
  contact: string
  phone: string
  creditLimit: number
  paymentTerm: number
  status: number
}

/** 启用客户精简列表（销售订单选择客户用） */
export function listCustomerOptions() {
  return request.get<unknown, CustomerOptionVO[]>('/platform/customer/options')
}

/** 客户档案展示对象 */
export interface CustomerVO {
  id: string
  customerCode: string
  customerName: string
  contact: string
  phone: string
  address: string
  taxNo: string
  creditLimit: number
  paymentTerm: number
  status: number
  createTime: string
  updateTime: string
}

/** 客户新增/修改入参；修改时需带 id */
export interface CustomerSavePayload {
  id?: string
  customerCode: string
  customerName: string
  contact?: string
  phone?: string
  address?: string
  taxNo?: string
  creditLimit: number
  paymentTerm: number
  status?: number
}

/** 客户分页查询 */
export function pageCustomer(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<CustomerVO>>('/platform/customer/page', { params })
}

/** 新增客户，返回主键（字符串） */
export function createCustomer(data: CustomerSavePayload) {
  return request.post<unknown, string>('/platform/customer', data)
}

/** 修改客户 */
export function updateCustomer(data: CustomerSavePayload) {
  return request.put<unknown, void>('/platform/customer', data)
}

/** 启用 / 停用客户：status=1 启用，status=0 停用 */
export function changeCustomerStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/customer/${id}/status`, null, { params: { status } })
}

/** 逻辑删除客户 */
export function deleteCustomer(id: string) {
  return request.delete<unknown, void>(`/platform/customer/${id}`)
}

// ==================== 用户管理 ====================

/** 用户展示对象 */
export interface UserVO {
  id: string
  username: string
  nickname: string
  deptId: string
  deptName: string
  phone: string
  email: string
  status: number
  remark: string
  createTime: string
  updateTime: string
  roles?: { id: string; roleKey: string; roleName: string }[]
}

/** 用户新增/修改入参 */
export interface UserSavePayload {
  id?: string
  username?: string
  nickname?: string
  password?: string
  deptId?: string
  phone?: string
  email?: string
  status?: number
  remark?: string
  roleIds?: string[]
}

/** 用户分页 */
export function pageUser(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<UserVO>>('/platform/user/page', { params })
}

/** 新增用户 */
export function createUser(data: UserSavePayload) {
  return request.post<unknown, string>('/platform/user', data)
}

/** 修改用户 */
export function updateUser(data: UserSavePayload) {
  return request.put<unknown, void>('/platform/user', data)
}

/** 删除用户 */
export function deleteUser(id: string) {
  return request.delete<unknown, void>(`/platform/user/${id}`)
}

/** 启用 / 停用用户 */
export function changeUserStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/user/${id}/status`, null, { params: { status } })
}

/** 重置密码 */
export function resetUserPassword(id: string, password: string) {
  return request.put<unknown, void>(`/platform/user/${id}/reset-password`, null, { params: { password } })
}

// ==================== 角色管理 ====================

/** 角色展示对象 */
export interface RoleVO {
  id: string
  roleKey: string
  roleName: string
  dataScope: number
  sort: number
  status: number
  remark: string
  createTime: string
  updateTime: string
  menuIds?: string[]
}

/** 角色新增/修改入参 */
export interface RoleSavePayload {
  id?: string
  roleKey?: string
  roleName?: string
  dataScope?: number
  sort?: number
  status?: number
  remark?: string
  menuIds?: string[]
}

/** 角色分页 */
export function pageRole(params: Record<string, unknown>) {
  return request.get<unknown, PageResult<RoleVO>>('/platform/role/page', { params })
}

/** 所有启用角色选项（用户表单选角色用） */
export interface RoleOptionVO {
  id: string
  roleKey: string
  roleName: string
  status: number
}
export function listRoleOptions() {
  return request.get<unknown, RoleOptionVO[]>('/platform/role/options')
}

/** 新增角色 */
export function createRole(data: RoleSavePayload) {
  return request.post<unknown, string>('/platform/role', data)
}

/** 修改角色 */
export function updateRole(data: RoleSavePayload) {
  return request.put<unknown, void>('/platform/role', data)
}

/** 删除角色 */
export function deleteRole(id: string) {
  return request.delete<unknown, void>(`/platform/role/${id}`)
}

/** 启用 / 停用角色 */
export function changeRoleStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/role/${id}/status`, null, { params: { status } })
}

// ==================== 菜单管理 ====================

/** 菜单树节点 */
export interface MenuNode {
  id: string
  parentId: string
  menuName: string
  menuType: string
  path: string
  component: string
  perms: string
  icon: string
  sort: number
  visible: number
  status: number
  children?: MenuNode[]
}

/** 菜单新增/修改入参 */
export interface MenuSavePayload {
  id?: string
  parentId?: string
  menuName?: string
  menuType?: string
  path?: string
  component?: string
  perms?: string
  icon?: string
  sort?: number
  visible?: number
  status?: number
}

/** 菜单管理树（包含停用） */
export function getMenuTree() {
  return request.get<unknown, MenuNode[]>('/platform/menu/tree')
}

/** 新增菜单 */
export function createMenu(data: MenuSavePayload) {
  return request.post<unknown, string>('/platform/menu', data)
}

/** 修改菜单 */
export function updateMenu(data: MenuSavePayload) {
  return request.put<unknown, void>('/platform/menu', data)
}

/** 删除菜单（有子节点会被拒绝） */
export function deleteMenu(id: string) {
  return request.delete<unknown, void>(`/platform/menu/${id}`)
}

/** 启用 / 停用菜单 */
export function changeMenuStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/menu/${id}/status`, null, { params: { status } })
}

// ==================== 部门管理 ====================

/** 部门树节点 */
export interface DeptNode {
  id: string
  parentId: string
  deptName: string
  leader: string
  phone: string
  sort: number
  status: number
  children?: DeptNode[]
}

/** 部门新增/修改入参 */
export interface DeptSavePayload {
  id?: string
  parentId?: string
  deptName?: string
  leader?: string
  phone?: string
  sort?: number
  status?: number
}

/** 部门管理树（包含停用，管理页用） */
export function getDeptTree() {
  return request.get<unknown, DeptNode[]>('/platform/dept/tree')
}

/** 新增部门 */
export function createDept(data: DeptSavePayload) {
  return request.post<unknown, string>('/platform/dept', data)
}

/** 修改部门 */
export function updateDept(data: DeptSavePayload) {
  return request.put<unknown, void>('/platform/dept', data)
}

/** 删除部门（有子部门或用户引用会被拒绝） */
export function deleteDept(id: string) {
  return request.delete<unknown, void>(`/platform/dept/${id}`)
}

/** 启用 / 停用部门 */
export function changeDeptStatus(id: string, status: number) {
  return request.put<unknown, void>(`/platform/dept/${id}/status`, null, { params: { status } })
}

// ========== 系统管理模块（补充） ==========
// 已有简化版：UserSavePayload / RoleSavePayload / MenuSavePayload / DeptSavePayload
//              UserVO / RoleVO / MenuNode / DeptNode
//              pageUser / pageRole / getMenuTree / getDeptTree / ...
// 此处仅追加已有未覆盖的 Action 和 VO

// ==================== 菜单路由 VO ====================

/** 菜单路由节点（用于前端动态路由注册；已有 MenuNode 不等价） */
export interface MenuRouteVO {
  id: string
  parentId: string
  name: string
  path: string
  component: string
  redirect?: string
  meta: {
    title: string
    icon: string
    hidden: boolean
    permission?: string
  }
  children: MenuRouteVO[]
}

// ==================== 用户补充 ====================

/** 用户详情（含角色 ID 列表；已有 UserVO 已含 roles 名称列表） */
export interface UserDetailVO extends UserVO {
  roleIds: string[]
}

/** 用户详情（含角色 ID） */
export function getUserDetail(id: string) {
  return request.get<unknown, UserDetailVO>(`/platform/user/${id}`)
}

/** 分配角色 */
export function changeUserRoles(id: string, roleIds: string[]) {
  return request.put<unknown, void>(`/platform/user/${id}/roles`, roleIds)
}

// ==================== 角色补充 ====================

/** 角色详情（已有 RoleVO 已含 menuIds 可选字段，此处仅显式化） */
export type RoleDetailVO = RoleVO

/** 角色详情（含菜单 ID） */
export function getRoleDetail(id: string) {
  return request.get<unknown, RoleDetailVO>(`/platform/role/${id}`)
}

/** 分配菜单 */
export function changeRoleMenus(id: string, menuIds: string[]) {
  return request.put<unknown, void>(`/platform/role/${id}/menus`, menuIds)
}

// ==================== 菜单补充 ====================

/** 当前登录用户的菜单路由（带 token，类型化；替代已有 getMenuRoutes 的 unknown[]） */
export function getCurrentUserRoutes() {
  return request.get<unknown, MenuRouteVO[]>('/platform/menu/routes')
}

/** 菜单详情 */
export function getMenuDetail(id: string) {
  return request.get<unknown, MenuNode>(`/platform/menu/${id}`)
}

// ==================== 部门补充 ====================

/** 启用部门精简列表（用户分配部门、表单级联用） */
export function listEnabledDepts() {
  return request.get<unknown, DeptNode[]>('/platform/dept/options')
}
