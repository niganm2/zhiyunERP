/**
 * 侧边菜单树（静态版）。
 * 后续 platform 菜单接口就绪后，用后端返回的菜单树替换这里的数据即可。
 */
export interface MenuNode {
  title: string
  icon: string
  /** 叶子节点的路由路径（不含前导斜杠） */
  path?: string
  children?: MenuNode[]
}

export const menuTree: MenuNode[] = [
  { title: '工作台', icon: 'HomeFilled', path: 'dashboard' },
  {
    title: '系统管理',
    icon: 'Setting',
    children: [
      { title: '用户管理', icon: 'User', path: 'system/user' },
      { title: '角色管理', icon: 'Avatar', path: 'system/role' },
      { title: '菜单管理', icon: 'Menu', path: 'system/menu' },
      { title: '部门管理', icon: 'OfficeBuilding', path: 'system/dept' },
      { title: '字典管理', icon: 'Collection', path: 'system/dict' }
    ]
  },
  {
    title: '主数据',
    icon: 'Files',
    children: [
      { title: '物料档案', icon: 'Box', path: 'master/material' },
      { title: '物料分类', icon: 'FolderOpened', path: 'master/category' },
      { title: '计量单位', icon: 'ScaleToOriginal', path: 'master/unit' },
      { title: 'BOM 管理', icon: 'Share', path: 'master/bom' },
      { title: '客户 / 供应商', icon: 'Connection', path: 'master/partner' },
      { title: '供应商价格', icon: 'PriceTag', path: 'master/supplier-price' },
      { title: '供应商档案', icon: 'Van', path: 'master/supplier' },
      { title: '客户档案', icon: 'User', path: 'master/customer' }
    ]
  },
  {
    title: '采购管理',
    icon: 'ShoppingCart',
    children: [
      { title: '采购订单', icon: 'Document', path: 'trade/purchase-order' },
      { title: '采购入库', icon: 'Download', path: 'trade/purchase-inbound' }
    ]
  },
  {
    title: '销售管理',
    icon: 'Sell',
    children: [
      { title: '销售订单', icon: 'Document', path: 'trade/sales-order' },
      { title: '销售出库', icon: 'Upload', path: 'trade/sales-outbound' }
    ]
  },
  {
    title: '库存管理',
    icon: 'Coin',
    children: [{ title: '库存查询与台账', icon: 'DataLine', path: 'inventory/stock' }]
  },
  {
    title: '生产管理',
    icon: 'SetUp',
    children: [
      { title: '生产工单', icon: 'Document', path: 'production/work-order' },
      { title: '生产领料', icon: 'Box', path: 'production/material-issue' },
      { title: '完工入库', icon: 'Finished', path: 'production/completion' },
      { title: 'MRP 运算', icon: 'Cpu', path: 'production/mrp' },
      { title: 'MRP 历史', icon: 'Clock', path: 'production/mrp-history' }
    ]
  },
  {
    title: '财务',
    icon: 'Money',
    children: [{ title: '应收应付', icon: 'Wallet', path: 'finance/settlement' }]
  },
  {
    title: '报表',
    icon: 'DataAnalysis',
    children: [{ title: '经营报表', icon: 'Histogram', path: 'report/index' }]
  }
]
