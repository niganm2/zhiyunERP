-- ============================================================
-- erp_prd · 生产域（erp-production 服务）
-- 说明：MRP 运算结果落表（批次 prd_mrp_run + 建议明细 prd_mrp_suggestion），
--       建议可转单并回写转单标记，避免同一批次重复转单
--       完工入库走「本地事务 + outbox + 提交后调库存 increase」
-- ============================================================
SET NAMES utf8mb4;
USE erp_prd;

CREATE TABLE IF NOT EXISTS prd_work_order (
    id            BIGINT        NOT NULL,
    wo_no         VARCHAR(40)   NOT NULL,
    material_id   BIGINT        NOT NULL COMMENT '产出物料（成品/半成品）',
    bom_id        BIGINT        NOT NULL DEFAULT 0,
    plan_qty      DECIMAL(18,4) NOT NULL,
    finished_qty  DECIMAL(18,4) NOT NULL DEFAULT 0,
    plan_start    DATE          NULL,
    plan_end      DATE          NULL,
    actual_start  DATETIME      NULL,
    actual_end    DATETIME      NULL,
    status        TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿 1待生产 2生产中 3已完工 4已关闭 5已作废',
    remark        VARCHAR(255)  NOT NULL DEFAULT '',
    deleted       TINYINT       NOT NULL DEFAULT 0,
    create_by     BIGINT        NOT NULL DEFAULT 0,
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT        NOT NULL DEFAULT 0,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wo_no (wo_no),
    KEY idx_material (material_id),
    KEY idx_status_plan (status, plan_start)
) ENGINE=InnoDB COMMENT='生产工单';

CREATE TABLE IF NOT EXISTS prd_work_order_line (
    id            BIGINT        NOT NULL,
    work_order_id BIGINT        NOT NULL,
    material_id   BIGINT        NOT NULL COMMENT '子件',
    require_qty   DECIMAL(18,4) NOT NULL COMMENT '按 BOM 展开的需求量（含损耗）',
    issued_qty    DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '已领料量',
    line_no       INT           NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wo_line (work_order_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='工单用料快照';

CREATE TABLE IF NOT EXISTS prd_material_issue (
    id            BIGINT       NOT NULL,
    issue_no      VARCHAR(40)  NOT NULL,
    work_order_id BIGINT       NOT NULL,
    warehouse_id  BIGINT       NOT NULL,
    issue_date    DATE         NOT NULL,
    status        TINYINT      NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已审核 3已完成 4已作废',
    remark        VARCHAR(255) NOT NULL DEFAULT '',
    deleted       TINYINT      NOT NULL DEFAULT 0,
    create_by     BIGINT       NOT NULL DEFAULT 0,
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT       NOT NULL DEFAULT 0,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_issue_no (issue_no),
    KEY idx_wo (work_order_id)
) ENGINE=InnoDB COMMENT='生产领料单';

CREATE TABLE IF NOT EXISTS prd_material_issue_line (
    id            BIGINT        NOT NULL,
    issue_id      BIGINT        NOT NULL,
    material_id   BIGINT        NOT NULL,
    qty           DECIMAL(18,4) NOT NULL,
    source_line_id BIGINT       NOT NULL DEFAULT 0 COMMENT '工单用料行ID',
    location_id   BIGINT        NOT NULL DEFAULT 0,
    line_no       INT           NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_issue_line (issue_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='生产领料行';

CREATE TABLE IF NOT EXISTS prd_completion (
    id            BIGINT        NOT NULL,
    completion_no VARCHAR(40)   NOT NULL,
    work_order_id BIGINT        NOT NULL,
    warehouse_id  BIGINT        NOT NULL,
    qty           DECIMAL(18,4) NOT NULL,
    unit_cost     DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '材料成本 + 固定工时费率',
    total_cost    DECIMAL(18,2) NOT NULL DEFAULT 0,
    complete_date DATE          NOT NULL,
    status        TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已审核 3已完成 4已作废',
    remark        VARCHAR(255)  NOT NULL DEFAULT '',
    deleted       TINYINT       NOT NULL DEFAULT 0,
    create_by     BIGINT        NOT NULL DEFAULT 0,
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT        NOT NULL DEFAULT 0,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_completion_no (completion_no),
    KEY idx_wo (work_order_id)
) ENGINE=InnoDB COMMENT='完工入库单';

CREATE TABLE IF NOT EXISTS prd_mrp_run (
    id                  BIGINT      NOT NULL,
    run_no              VARCHAR(40) NOT NULL COMMENT '运算单号 MRP + yyyyMMdd + 4位流水',
    plan_date           DATE        NOT NULL COMMENT '运算日期',
    date_to             DATE        NULL COMMENT '需求截止日期，空表示不限',
    use_stock           TINYINT     NOT NULL DEFAULT 1 COMMENT '是否扣减库存',
    use_reserved        TINYINT     NOT NULL DEFAULT 1 COMMENT '是否扣减已预占量',
    demand_order_count  INT         NOT NULL DEFAULT 0 COMMENT '参与运算的销售订单数',
    demand_count        INT         NOT NULL DEFAULT 0 COMMENT '参与运算的需求行数',
    suggestion_count    INT         NOT NULL DEFAULT 0 COMMENT '建议总条数',
    purchase_count      INT         NOT NULL DEFAULT 0 COMMENT '采购建议条数',
    produce_count       INT         NOT NULL DEFAULT 0 COMMENT '生产建议条数',
    create_by           BIGINT      NOT NULL DEFAULT 0,
    create_time         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_run_no (run_no),
    KEY idx_plan_date (plan_date)
) ENGINE=InnoDB COMMENT='MRP 运算批次';

CREATE TABLE IF NOT EXISTS prd_mrp_suggestion (
    id            BIGINT        NOT NULL,
    run_id        BIGINT        NOT NULL COMMENT '运算批次 ID',
    line_no       INT           NOT NULL DEFAULT 1 COMMENT '批次内行号',
    level         INT           NOT NULL DEFAULT 0 COMMENT '需求层级：0 独立需求，1+ BOM 展开',
    material_id   BIGINT        NOT NULL,
    material_code VARCHAR(40)   NOT NULL DEFAULT '',
    material_name VARCHAR(100)  NOT NULL DEFAULT '',
    spec          VARCHAR(100)  NOT NULL DEFAULT '',
    unit_name     VARCHAR(20)   NOT NULL DEFAULT '',
    demand_qty    DECIMAL(18,4) NOT NULL COMMENT '毛需求',
    stock_qty     DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '现有库存',
    reserved_qty  DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '已预占',
    available_qty DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '可用量',
    suggest_qty   DECIMAL(18,4) NOT NULL COMMENT '建议数量（净需求）',
    suggest_type  TINYINT       NOT NULL COMMENT '1 采购建议 / 2 生产建议',
    bom_code      VARCHAR(40)   NULL COMMENT '生产建议命中的 BOM 编码',
    source        VARCHAR(500)  NOT NULL DEFAULT '' COMMENT '需求来源',
    supplier_id   BIGINT        NOT NULL DEFAULT 0 COMMENT '建议供应商 ID：按供应商价格取最新生效价，0 表示未匹配',
    supplier_name VARCHAR(128)  NOT NULL DEFAULT '' COMMENT '建议供应商名称',
    suggest_price DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '建议未税单价（来自供应商价格）',
    tax_rate      DECIMAL(6,4)  NOT NULL DEFAULT 0 COMMENT '建议税率（来自供应商价格）',
    convert_status TINYINT      NOT NULL DEFAULT 0 COMMENT '0 未转单 / 1 已转单',
    convert_type  TINYINT       NULL COMMENT '1 转采购订单 / 2 转生产工单',
    convert_doc_no VARCHAR(40)  NOT NULL DEFAULT '' COMMENT '转单生成的单据号',
    convert_time  DATETIME      NULL COMMENT '转单时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_run_line (run_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='MRP 建议明细';

CREATE TABLE IF NOT EXISTS msg_outbox (
    id              BIGINT       NOT NULL,
    biz_type        VARCHAR(32)  NOT NULL,
    biz_doc_no      VARCHAR(64)  NOT NULL,
    action          VARCHAR(32)  NOT NULL COMMENT 'increase / confirm / release',
    payload         TEXT         NOT NULL,
    status          TINYINT      NOT NULL DEFAULT 0 COMMENT '0待投递 1成功 2死信',
    retry_count     INT          NOT NULL DEFAULT 0,
    next_retry_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error      VARCHAR(500) NOT NULL DEFAULT '',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_outbox (biz_type, biz_doc_no, action),
    KEY idx_status_retry (status, next_retry_time)
) ENGINE=InnoDB COMMENT='本地消息表';
