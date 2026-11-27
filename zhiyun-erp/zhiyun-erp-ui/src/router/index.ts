import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'

import Layout from '@/layout/index.vue'

/**
 * 开发期免登录：VITE_SKIP_AUTH=true 时自动写入本地开发 token，
 * 打开页面直接进入工作台，不必每次走登录页。
 * 接入真实登录后把该开关置为 false 即可。
 */
if (import.meta.env.VITE_SKIP_AUTH === 'true' && !localStorage.getItem('erp-token')) {
  localStorage.setItem('erp-token', 'dev-token')
  localStorage.setItem('erp-username', 'admin')
}

/**
 * 骨架阶段使用静态路由。
 * 后续 platform 菜单接口就绪后：登录 → 拉取菜单树 → 递归生成路由 → router.addRoute 注入。
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', hidden: true }
  },
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'Dashboard', component: () => import('@/views/dashboard/index.vue'), meta: { title: '工作台' } },

      // 系统管理
      { path: 'system/user', name: 'SysUser', component: () => import('@/views/system/user/index.vue'), meta: { title: '用户管理' } },
      { path: 'system/role', name: 'SysRole', component: () => import('@/views/system/role/index.vue'), meta: { title: '角色管理' } },
      { path: 'system/menu', name: 'SysMenu', component: () => import('@/views/system/menu/index.vue'), meta: { title: '菜单管理' } },
      { path: 'system/dept', name: 'SysDept', component: () => import('@/views/system/dept/index.vue'), meta: { title: '部门管理' } },
      { path: 'system/dict', name: 'SysDict', component: () => import('@/views/system/dict/index.vue'), meta: { title: '字典管理' } },

      // 主数据
      { path: 'master/material', name: 'MasterMaterial', component: () => import('@/views/material/index.vue'), meta: { title: '物料档案' } },
      { path: 'master/category', name: 'MasterCategory', component: () => import('@/views/master/category/index.vue'), meta: { title: '物料分类' } },
      { path: 'master/unit', name: 'MasterUnit', component: () => import('@/views/master/unit/index.vue'), meta: { title: '计量单位' } },
      { path: 'master/bom', name: 'MasterBom', component: () => import('@/views/master/bom/index.vue'), meta: { title: 'BOM 管理' } },
      { path: 'master/partner', name: 'MasterPartner', component: () => import('@/views/master/partner/index.vue'), meta: { title: '客户 / 供应商' } },
      { path: 'master/supplier-price', name: 'MasterSupplierPrice', component: () => import('@/views/master/supplier-price/index.vue'), meta: { title: '供应商价格' } },
      { path: 'master/supplier', name: 'MasterSupplier', component: () => import('@/views/master/supplier/index.vue'), meta: { title: '供应商档案' } },
      { path: 'master/customer', name: 'MasterCustomer', component: () => import('@/views/master/customer/index.vue'), meta: { title: '客户档案' } },

      // 采购 / 销售
      { path: 'trade/purchase-order', name: 'PurchaseOrder', component: () => import('@/views/trade/purchase-order/index.vue'), meta: { title: '采购订单' } },
      { path: 'trade/purchase-inbound', name: 'PurchaseInbound', component: () => import('@/views/trade/purchase-inbound/index.vue'), meta: { title: '采购入库' } },
      { path: 'trade/sales-order', name: 'SalesOrder', component: () => import('@/views/trade/sales-order/index.vue'), meta: { title: '销售订单' } },
      { path: 'trade/sales-outbound', name: 'SalesOutbound', component: () => import('@/views/trade/sales-outbound/index.vue'), meta: { title: '销售出库' } },

      // 库存
      { path: 'inventory/stock', name: 'InventoryStock', component: () => import('@/views/inventory/stock/index.vue'), meta: { title: '库存查询与台账' } },

      // 生产
      { path: 'production/work-order', name: 'WorkOrder', component: () => import('@/views/production/work-order/index.vue'), meta: { title: '生产工单' } },
      { path: 'production/material-issue', name: 'MaterialIssue', component: () => import('@/views/production/material-issue/index.vue'), meta: { title: '生产领料' } },
      { path: 'production/completion', name: 'Completion', component: () => import('@/views/production/completion/index.vue'), meta: { title: '完工入库' } },
      { path: 'production/mrp', name: 'Mrp', component: () => import('@/views/production/mrp/index.vue'), meta: { title: 'MRP 运算' } },
      { path: 'production/mrp-history', name: 'MrpHistory', component: () => import('@/views/production/mrp-history/index.vue'), meta: { title: 'MRP 历史' } },

      // 财务 / 报表
      { path: 'finance/settlement', name: 'FinanceSettlement', component: () => import('@/views/finance/settlement/index.vue'), meta: { title: '应收应付' } },
      { path: 'report/index', name: 'Report', component: () => import('@/views/report/index.vue'), meta: { title: '经营报表' } }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const token = localStorage.getItem('erp-token')
  if (!token && to.path !== '/login') {
    return { path: '/login' }
  }
  if (token && to.path === '/login') {
    return { path: '/' }
  }
  return true
})

export default router
