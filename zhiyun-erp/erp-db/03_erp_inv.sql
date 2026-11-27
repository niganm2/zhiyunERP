-- ============================================================
-- erp_inv · 库存域（erp-inventory 服务）
-- 核心约束：
--   1. inv_stock 是唯一库存写入口，其他服务只能通过接口调用
--   2. location_id NOT NULL DEFAULT 0（无仓位用 0），否则 MySQL 唯一索引对 NULL 不去重
--   3. inv_stock_txn 只增不改，按 (biz_type, biz_doc_no, line_no) 幂等
--   4. inv_reservation.expire_time 默认 2 小时，释放前必须查单据状态
-- ============================================================
SET NAMES utf8mb4;
USE erp_inv;

CREATE TABLE IF NOT EXISTS inv_stock (
    id           BIGINT        NOT NULL,
    material_id  BIGINT        NOT NULL,
    warehouse_id BIGINT        NOT NULL,
    location_id  BIGINT        NOT NULL DEFAULT 0 COMMENT '0 表示不管理仓位',
    qty_on_hand  DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '现存量',
    qty_locked   DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '预占量',
    avg_cost     DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '移动加权平均成本',
    version      INT           NOT NULL DEFAULT 0 COMMENT '乐观锁',
    update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_stock (material_id, warehouse_id, location_id),
    KEY idx_warehouse (warehouse_id)
) ENGINE=InnoDB COMMENT='库存余额';

CREATE TABLE IF NOT EXISTS inv_stock_txn (
    id           BIGINT        NOT NULL,
    txn_no       VARCHAR(40)   NOT NULL COMMENT '台账流水号',
    biz_type     TINYINT       NOT NULL COMMENT '1采购入库 2销售出库 3生产领料 4完工入库 5盘盈 6盘亏 7调拨',
    biz_doc_no   VARCHAR(64)   NOT NULL COMMENT '来源单据号',
    line_no      INT           NOT NULL DEFAULT 1 COMMENT '来源单据行号',
    direction    TINYINT       NOT NULL COMMENT '1入库 -1出库',
    qty          DECIMAL(18,4) NOT NULL,
    qty_before   DECIMAL(18,4) NOT NULL,
    qty_after    DECIMAL(18,4) NOT NULL,
    unit_cost    DECIMAL(18,4) NOT NULL DEFAULT 0,
    amount       DECIMAL(18,2) NOT NULL DEFAULT 0,
    material_id  BIGINT        NOT NULL,
    warehouse_id BIGINT        NOT NULL,
    location_id  BIGINT        NOT NULL DEFAULT 0,
    operator     VARCHAR(64)   NOT NULL DEFAULT '',
    remark       VARCHAR(255)  NOT NULL DEFAULT '',
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_txn_biz (biz_type, biz_doc_no, line_no),
    KEY idx_material_time (material_id, create_time),
    KEY idx_doc (biz_doc_no)
) ENGINE=InnoDB COMMENT='库存台账（只增不改）';

CREATE TABLE IF NOT EXISTS inv_reservation (
    id           BIGINT        NOT NULL COMMENT '预占单ID（雪花）',
    biz_type     TINYINT       NOT NULL COMMENT '1销售出库 2生产领料 3其他',
    biz_doc_no   VARCHAR(64)   NOT NULL,
    line_no      INT           NOT NULL DEFAULT 1,
    material_id  BIGINT        NOT NULL,
    warehouse_id BIGINT        NOT NULL,
    location_id  BIGINT        NOT NULL DEFAULT 0,
    qty          DECIMAL(18,4) NOT NULL,
    status       TINYINT       NOT NULL DEFAULT 0 COMMENT '0预占中 1已确认 2已释放 3已过期',
    expire_time  DATETIME      NOT NULL COMMENT '默认 2 小时，必须大于 confirm 重试窗口',
    confirm_time DATETIME      NULL,
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reservation_biz (biz_type, biz_doc_no, line_no),
    KEY idx_status_expire (status, expire_time),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='库存预占单';

CREATE TABLE IF NOT EXISTS inv_check (
    id           BIGINT       NOT NULL,
    check_no     VARCHAR(40)  NOT NULL,
    warehouse_id BIGINT       NOT NULL,
    check_type   TINYINT      NOT NULL DEFAULT 1 COMMENT '1全盘 2抽盘',
    check_date   DATE         NOT NULL,
    status       TINYINT      NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已审核 3已完成 4已作废',
    operator     VARCHAR(64)  NOT NULL DEFAULT '',
    remark       VARCHAR(255) NOT NULL DEFAULT '',
    deleted      TINYINT      NOT NULL DEFAULT 0,
    create_by    BIGINT       NOT NULL DEFAULT 0,
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by    BIGINT       NOT NULL DEFAULT 0,
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_check_no (check_no),
    KEY idx_warehouse_date (warehouse_id, check_date)
) ENGINE=InnoDB COMMENT='盘点单';

CREATE TABLE IF NOT EXISTS inv_check_line (
    id          BIGINT        NOT NULL,
    check_id    BIGINT        NOT NULL,
    material_id BIGINT        NOT NULL,
    location_id BIGINT        NOT NULL DEFAULT 0,
    book_qty    DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '账面量',
    actual_qty  DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '实盘量',
    diff_qty    DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '差异量',
    cost_price  DECIMAL(18,4) NOT NULL DEFAULT 0,
    line_no     INT           NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_check_line (check_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='盘点明细';
