-- ============================================================
-- 初始化数据（可重复执行，全部使用 INSERT IGNORE）
-- 账号：admin / admin123（BCrypt 密文，来源 RuoYi 默认种子）
-- 若登录失败，用 BCryptPasswordEncoder 重算后再 UPDATE sys_user
-- ============================================================
SET NAMES utf8mb4;

-- ---------- erp_sys ----------
USE erp_sys;

INSERT IGNORE INTO sys_dept (id, parent_id, dept_name, leader, sort) VALUES
 (1, 0, '总部',     '管理员', 1),
 (2, 1, '采购部',   '',       2),
 (3, 1, '销售部',   '',       3),
 (4, 1, '仓储部',   '',       4),
 (5, 1, '生产部',   '',       5),
 (6, 1, '财务部',   '',       6);

INSERT IGNORE INTO sys_role (id, role_key, role_name, data_scope, sort) VALUES
 (1, 'admin',      '超级管理员', 1, 1),
 (2, 'purchase',   '采购员',     3, 2),
 (3, 'sales',      '销售员',     3, 3),
 (4, 'warehouse',  '仓管员',     3, 4),
 (5, 'production', '生产计划员', 3, 5),
 (6, 'finance',    '财务',       3, 6);

INSERT IGNORE INTO sys_user (id, username, password, nickname, dept_id, status) VALUES
 (1, 'admin', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '管理员', 1, 1);

INSERT IGNORE INTO sys_user_role (id, user_id, role_id) VALUES (1, 1, 1);

INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, sort) VALUES
 (1,  0, '系统管理', 'M', '/system',        '',                  '',                     10),
 (2,  1, '用户管理', 'C', 'system/user',   'system/user/index', 'system:user:list',     11),
 (3,  1, '角色管理', 'C', 'system/role',   'system/role/index', 'system:role:list',     12),
 (4,  1, '菜单管理', 'C', 'system/menu',   'system/menu/index', 'system:menu:list',     13),
 (10, 0, '基础资料', 'M', '/basedata',      '',                  '',                     20),
 (11, 10, '物料档案', 'C', 'basedata/material', 'basedata/material/index', 'md:material:list', 21),
 (12, 10, 'BOM 管理', 'C', 'basedata/bom',      'basedata/bom/index',      'md:bom:list',      22),
 (13, 10, '客户供应商', 'C', 'basedata/partner', 'basedata/partner/index', 'md:partner:list',  23),
 (14, 10, '仓库仓位', 'C', 'basedata/warehouse', 'basedata/warehouse/index', 'md:warehouse:list', 24),
 (20, 0, '库存管理', 'M', '/inventory',     '',                       '',                     30),
 (21, 20, '库存查询', 'C', 'inventory/stock', 'inventory/stock/index', 'inv:stock:list',    31),
 (22, 20, '库存台账', 'C', 'inventory/txn',   'inventory/txn/index',   'inv:txn:list',      32),
 (23, 20, '盘点管理', 'C', 'inventory/check', 'inventory/check/index', 'inv:check:list',    33),
 (30, 0, '采购销售', 'M', '/trade',          '',                     '',                     40),
 (31, 30, '采购申请', 'C', 'trade/requisition', 'trade/requisition/index', 'trade:req:list',  41),
 (32, 30, '采购订单', 'C', 'trade/purchase',    'trade/purchase/index',    'trade:po:list',   42),
 (33, 30, '采购入库', 'C', 'trade/inbound',     'trade/inbound/index',     'trade:in:list',   43),
 (34, 30, '销售订单', 'C', 'trade/sales',       'trade/sales/index',       'trade:so:list',   44),
 (35, 30, '销售出库', 'C', 'trade/outbound',    'trade/outbound/index',    'trade:out:list',  45),
 (36, 30, '发票管理', 'C', 'trade/invoice',     'trade/invoice/index',     'trade:inv:list',  46),
 (37, 30, '应收应付', 'C', 'trade/finance',     'trade/finance/index',     'trade:fin:list',  47),
 (40, 0, '生产管理', 'M', '/production',     '',                        '',                     50),
 (41, 40, '生产工单', 'C', 'production/workorder', 'production/workorder/index', 'prd:wo:list',  51),
 (42, 40, '生产领料', 'C', 'production/issue',     'production/issue/index',     'prd:issue:list', 52),
 (43, 40, '完工入库', 'C', 'production/completion', 'production/completion/index', 'prd:comp:list', 53),
 (44, 40, 'MRP 运算', 'C', 'production/mrp',       'production/mrp/index',       'prd:mrp:run',   54);

-- 超级管理员：全部菜单
INSERT IGNORE INTO sys_role_menu (id, role_id, menu_id)
SELECT 100000 + id, 1, id FROM sys_menu;

-- 各业务角色：只给对应目录
INSERT IGNORE INTO sys_role_menu (id, role_id, menu_id) VALUES
 (200001, 2, 30), (200002, 2, 31), (200003, 2, 32), (200004, 2, 33),
 (300001, 3, 30), (300002, 3, 34), (300003, 3, 35), (300004, 3, 36), (300005, 3, 37),
 (400001, 4, 20), (400002, 4, 21), (400003, 4, 22), (400004, 4, 23), (400005, 4, 33), (400006, 4, 35),
 (500001, 5, 40), (500002, 5, 41), (500003, 5, 42), (500004, 5, 43), (500005, 5, 44),
 (600001, 6, 36), (600002, 6, 37);

INSERT IGNORE INTO sys_dict_type (id, dict_type, dict_name) VALUES
 (7001, 'erp_doc_status',    '单据状态'),
 (7002, 'erp_material_type', '物料类型'),
 (7003, 'erp_biz_type',      '库存业务类型'),
 (7004, 'erp_settle_type',   '收付款类型');

INSERT IGNORE INTO sys_dict_data (id, dict_type, dict_label, dict_value, sort) VALUES
 (7101, 'erp_doc_status', '草稿',   '0', 1),
 (7102, 'erp_doc_status', '待审核', '1', 2),
 (7103, 'erp_doc_status', '已审核', '2', 3),
 (7104, 'erp_doc_status', '已完成', '3', 4),
 (7105, 'erp_doc_status', '已作废', '4', 5),
 (7201, 'erp_material_type', '原材料', '1', 1),
 (7202, 'erp_material_type', '半成品', '2', 2),
 (7203, 'erp_material_type', '成品',   '3', 3),
 (7204, 'erp_material_type', '外购件', '4', 4),
 (7301, 'erp_biz_type', '采购入库', '1', 1),
 (7302, 'erp_biz_type', '销售出库', '2', 2),
 (7303, 'erp_biz_type', '生产领料', '3', 3),
 (7304, 'erp_biz_type', '完工入库', '4', 4),
 (7305, 'erp_biz_type', '盘盈',     '5', 5),
 (7306, 'erp_biz_type', '盘亏',     '6', 6),
 (7307, 'erp_biz_type', '调拨',     '7', 7),
 (7401, 'erp_settle_type', '收款', '1', 1),
 (7402, 'erp_settle_type', '付款', '2', 2);

-- ---------- erp_md ----------
USE erp_md;

INSERT IGNORE INTO md_unit (id, unit_code, unit_name, qty_scale) VALUES
 (1001, 'PCS', '个',   0),
 (1002, 'KG',  '千克', 3),
 (1003, 'M',   '米',   2),
 (1004, 'SET', '套',   0);

INSERT IGNORE INTO md_material_category (id, parent_id, category_code, category_name, sort) VALUES
 (2001, 0, 'C01', '原材料', 1),
 (2002, 0, 'C02', '半成品', 2),
 (2003, 0, 'C03', '成品',   3);

INSERT IGNORE INTO md_material (id, material_code, material_name, category_id, unit_id, material_type, spec, safety_stock, avg_cost) VALUES
 (3001, 'M-001',  '冷轧钢板 1.2mm', 2001, 1002, 1, '1.2mm*1250', 100, 5.2000),
 (3002, 'M-002',  '内六角螺栓 M8', 2001, 1001, 1, 'M8*20',      500, 0.3500),
 (3003, 'FG-001', '装配件 A',      2003, 1004, 3, '标准款',      10, 0.0000);

INSERT IGNORE INTO md_warehouse (id, warehouse_code, warehouse_name, address, manager) VALUES
 (4001, 'WH01', '主仓', '一号厂房一层', '张仓');

INSERT IGNORE INTO md_location (id, warehouse_id, location_code, location_name) VALUES
 (4101, 4001, 'A-01-01', 'A区一排一层'),
 (4102, 4001, 'A-01-02', 'A区一排二层');

INSERT IGNORE INTO md_bom (id, bom_code, material_id, bom_version, effective_date, status) VALUES
 (5001, 'BOM-FG-001', 3003, 'V1', '2026-01-01', 1);

INSERT IGNORE INTO md_bom_line (id, bom_id, material_id, qty_per, loss_rate, line_no) VALUES
 (5002, 5001, 3001, 2.0000, 0.0200, 1),
 (5003, 5001, 3002, 8.0000, 0.0100, 2);

INSERT IGNORE INTO md_customer (id, customer_code, customer_name, contact, phone, credit_limit, payment_term) VALUES
 (6001, 'CUS-001', '华东机械有限公司', '王经理', '13800000001', 200000.00, 30);

INSERT IGNORE INTO md_supplier (id, supplier_code, supplier_name, contact, phone, payment_term) VALUES
 (6101, 'SUP-001', '宝钢贸易有限公司', '李经理', '13900000001', 45),
 (6102, 'SUP-002', '华东紧固件有限公司', '王经理', '13900000002', 30);

INSERT IGNORE INTO md_supplier_price (id, supplier_id, material_id, price, tax_rate, effective_date) VALUES
 (6201, 6101, 3001, 5.2000, 0.1300, '2026-01-01'),
 (6202, 6101, 3002, 0.3500, 0.1300, '2026-01-01'),
 (6203, 6102, 3002, 0.4000, 0.1300, '2026-06-01');
