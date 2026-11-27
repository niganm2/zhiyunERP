-- ============================================================
-- erp_trade · 采购 / 销售 / 财务域（erp-trade 服务）
-- 约定：
--   单据 status：0草稿 1待审核 2已审核 3已完成 4已作废
--   采购入库、完工入库：本地事务落单 + 写 msg_outbox，提交后调库存 increase
--   销售出库：预占 → 本地事务落单 + 写 msg_outbox → confirm（由 outbox 保证不丢）
--   不使用外键；跨服务数据通过 erp-api 的 DTO 传递
-- ============================================================
SET NAMES utf8mb4;
USE erp_trade;

CREATE TABLE IF NOT EXISTS pur_requisition (
    id          BIGINT       NOT NULL,
    req_no      VARCHAR(40)  NOT NULL,
    req_date    DATE         NOT NULL,
    dept_id     BIGINT       NOT NULL DEFAULT 0,
    requester   VARCHAR(64)  NOT NULL DEFAULT '',
    status      TINYINT      NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已审核 3已转采购 4已作废',
    remark      VARCHAR(255) NOT NULL DEFAULT '',
    deleted     TINYINT      NOT NULL DEFAULT 0,
    create_by   BIGINT       NOT NULL DEFAULT 0,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT       NOT NULL DEFAULT 0,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_req_no (req_no),
    KEY idx_status_date (status, req_date)
) ENGINE=InnoDB COMMENT='采购申请';

CREATE TABLE IF NOT EXISTS pur_requisition_line (
    id                  BIGINT        NOT NULL,
    requisition_id      BIGINT        NOT NULL,
    material_id         BIGINT        NOT NULL,
    qty                 DECIMAL(18,4) NOT NULL,
    suggest_supplier_id BIGINT        NOT NULL DEFAULT 0,
    arrive_date         DATE          NULL,
    line_no             INT           NOT NULL DEFAULT 1,
    remark              VARCHAR(255)  NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    UNIQUE KEY uk_req_line (requisition_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='采购申请行';

CREATE TABLE IF NOT EXISTS pur_order (
    id           BIGINT        NOT NULL,
    order_no     VARCHAR(40)   NOT NULL,
    supplier_id  BIGINT        NOT NULL,
    order_date   DATE          NOT NULL,
    expect_date  DATE          NULL,
    total_qty    DECIMAL(18,4) NOT NULL DEFAULT 0,
    total_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
    status       TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已审核 3已完成 4已作废',
    remark       VARCHAR(255)  NOT NULL DEFAULT '',
    deleted      TINYINT       NOT NULL DEFAULT 0,
    create_by    BIGINT        NOT NULL DEFAULT 0,
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by    BIGINT        NOT NULL DEFAULT 0,
    update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_po_no (order_no),
    KEY idx_supplier (supplier_id),
    KEY idx_status_date (status, order_date)
) ENGINE=InnoDB COMMENT='采购订单';

CREATE TABLE IF NOT EXISTS pur_order_line (
    id           BIGINT        NOT NULL,
    order_id     BIGINT        NOT NULL,
    material_id  BIGINT        NOT NULL,
    qty          DECIMAL(18,4) NOT NULL,
    price        DECIMAL(18,4) NOT NULL DEFAULT 0,
    tax_rate     DECIMAL(6,4)  NOT NULL DEFAULT 0,
    amount       DECIMAL(18,2) NOT NULL DEFAULT 0,
    received_qty DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '已入库量',
    line_no      INT           NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_po_line (order_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='采购订单行';

CREATE TABLE IF NOT EXISTS pur_inbound (
    id           BIGINT        NOT NULL,
    inbound_no   VARCHAR(40)   NOT NULL,
    source_doc_no VARCHAR(40)  NOT NULL DEFAULT '' COMMENT '来源采购订单号',
    supplier_id  BIGINT        NOT NULL,
    warehouse_id BIGINT        NOT NULL,
    inbound_date DATE          NOT NULL,
    total_qty    DECIMAL(18,4) NOT NULL DEFAULT 0,
    total_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
    status       TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已审核 3已完成 4已作废',
    remark       VARCHAR(255)  NOT NULL DEFAULT '',
    deleted      TINYINT       NOT NULL DEFAULT 0,
    create_by    BIGINT        NOT NULL DEFAULT 0,
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by    BIGINT        NOT NULL DEFAULT 0,
    update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_inbound_no (inbound_no),
    KEY idx_source (source_doc_no),
    KEY idx_status_date (status, inbound_date)
) ENGINE=InnoDB COMMENT='采购入库单';

CREATE TABLE IF NOT EXISTS pur_inbound_line (
    id            BIGINT        NOT NULL,
    inbound_id    BIGINT        NOT NULL,
    material_id   BIGINT        NOT NULL,
    qty           DECIMAL(18,4) NOT NULL,
    price         DECIMAL(18,4) NOT NULL DEFAULT 0,
    amount        DECIMAL(18,2) NOT NULL DEFAULT 0,
    source_line_id BIGINT       NOT NULL DEFAULT 0 COMMENT '采购订单行ID',
    location_id   BIGINT        NOT NULL DEFAULT 0,
    line_no       INT           NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_inbound_line (inbound_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='采购入库行';

CREATE TABLE IF NOT EXISTS sal_order (
    id                BIGINT        NOT NULL,
    order_no          VARCHAR(40)   NOT NULL,
    customer_id       BIGINT        NOT NULL,
    order_date        DATE          NOT NULL,
    delivery_date     DATE          NULL,
    total_qty         DECIMAL(18,4) NOT NULL DEFAULT 0,
    total_amount      DECIMAL(18,2) NOT NULL DEFAULT 0,
    credit_check_flag TINYINT       NOT NULL DEFAULT 0 COMMENT '1已通过信用校验',
    status            TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已审核 3已完成 4已作废',
    remark            VARCHAR(255)  NOT NULL DEFAULT '',
    deleted           TINYINT       NOT NULL DEFAULT 0,
    create_by         BIGINT        NOT NULL DEFAULT 0,
    create_time       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by         BIGINT        NOT NULL DEFAULT 0,
    update_time       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_so_no (order_no),
    KEY idx_customer (customer_id),
    KEY idx_status_date (status, order_date)
) ENGINE=InnoDB COMMENT='销售订单';

CREATE TABLE IF NOT EXISTS sal_order_line (
    id           BIGINT        NOT NULL,
    order_id     BIGINT        NOT NULL,
    material_id  BIGINT        NOT NULL,
    qty          DECIMAL(18,4) NOT NULL,
    price        DECIMAL(18,4) NOT NULL DEFAULT 0,
    tax_rate     DECIMAL(6,4)  NOT NULL DEFAULT 0,
    amount       DECIMAL(18,2) NOT NULL DEFAULT 0,
    shipped_qty  DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '已出库量',
    line_no      INT           NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_so_line (order_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='销售订单行';

CREATE TABLE IF NOT EXISTS sal_outbound (
    id           BIGINT        NOT NULL,
    outbound_no  VARCHAR(40)   NOT NULL,
    source_doc_no VARCHAR(40)  NOT NULL DEFAULT '' COMMENT '来源销售订单号',
    customer_id  BIGINT        NOT NULL,
    warehouse_id BIGINT        NOT NULL,
    outbound_date DATE         NOT NULL,
    total_qty    DECIMAL(18,4) NOT NULL DEFAULT 0,
    total_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
    total_cost   DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '出库成本合计',
    status       TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已审核 3已完成 4已作废',
    remark       VARCHAR(255)  NOT NULL DEFAULT '',
    deleted      TINYINT       NOT NULL DEFAULT 0,
    create_by    BIGINT        NOT NULL DEFAULT 0,
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by    BIGINT        NOT NULL DEFAULT 0,
    update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_outbound_no (outbound_no),
    KEY idx_source (source_doc_no),
    KEY idx_status_date (status, outbound_date)
) ENGINE=InnoDB COMMENT='销售出库单';

CREATE TABLE IF NOT EXISTS sal_outbound_line (
    id             BIGINT        NOT NULL,
    outbound_id    BIGINT        NOT NULL,
    material_id    BIGINT        NOT NULL,
    qty            DECIMAL(18,4) NOT NULL,
    price          DECIMAL(18,4) NOT NULL DEFAULT 0,
    cost_price     DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '出库时点的移动平均成本',
    amount         DECIMAL(18,2) NOT NULL DEFAULT 0,
    source_line_id BIGINT        NOT NULL DEFAULT 0 COMMENT '销售订单行ID',
    location_id    BIGINT        NOT NULL DEFAULT 0,
    line_no        INT           NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_outbound_line (outbound_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='销售出库行';

CREATE TABLE IF NOT EXISTS fin_invoice (
    id            BIGINT        NOT NULL,
    invoice_no    VARCHAR(64)   NOT NULL,
    invoice_type  TINYINT       NOT NULL COMMENT '1采购发票 2销售发票',
    source_doc_no VARCHAR(40)   NOT NULL DEFAULT '',
    partner_id    BIGINT        NOT NULL COMMENT '客户或供应商',
    invoice_date  DATE          NOT NULL,
    amount        DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '不含税金额',
    tax_amount    DECIMAL(18,2) NOT NULL DEFAULT 0,
    total_amount  DECIMAL(18,2) NOT NULL DEFAULT 0,
    status        TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿 1待审核 2已审核 3已核销 4已作废',
    remark        VARCHAR(255)  NOT NULL DEFAULT '',
    deleted       TINYINT       NOT NULL DEFAULT 0,
    create_by     BIGINT        NOT NULL DEFAULT 0,
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT        NOT NULL DEFAULT 0,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_invoice_no (invoice_no),
    KEY idx_type_date (invoice_type, invoice_date),
    KEY idx_partner (partner_id)
) ENGINE=InnoDB COMMENT='发票';

CREATE TABLE IF NOT EXISTS fin_invoice_line (
    id          BIGINT        NOT NULL,
    invoice_id  BIGINT        NOT NULL,
    material_id BIGINT        NOT NULL DEFAULT 0,
    qty         DECIMAL(18,4) NOT NULL DEFAULT 0,
    price       DECIMAL(18,4) NOT NULL DEFAULT 0,
    tax_rate    DECIMAL(6,4)  NOT NULL DEFAULT 0,
    amount      DECIMAL(18,2) NOT NULL DEFAULT 0,
    line_no     INT           NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_invoice_line (invoice_id, line_no)
) ENGINE=InnoDB COMMENT='发票明细';

CREATE TABLE IF NOT EXISTS fin_receivable (
    id              BIGINT        NOT NULL,
    ar_no           VARCHAR(40)   NOT NULL,
    invoice_id      BIGINT        NOT NULL DEFAULT 0,
    source_doc_no   VARCHAR(40)   NOT NULL DEFAULT '',
    customer_id     BIGINT        NOT NULL,
    amount          DECIMAL(18,2) NOT NULL,
    received_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
    due_date        DATE          NULL,
    status          TINYINT       NOT NULL DEFAULT 0 COMMENT '0未收款 1部分收款 2已收清 3已作废',
    deleted         TINYINT       NOT NULL DEFAULT 0,
    create_by       BIGINT        NOT NULL DEFAULT 0,
    create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by       BIGINT        NOT NULL DEFAULT 0,
    update_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ar_no (ar_no),
    KEY idx_customer_status (customer_id, status)
) ENGINE=InnoDB COMMENT='应收';

CREATE TABLE IF NOT EXISTS fin_payable (
    id          BIGINT        NOT NULL,
    ap_no       VARCHAR(40)   NOT NULL,
    invoice_id  BIGINT        NOT NULL DEFAULT 0,
    source_doc_no VARCHAR(40) NOT NULL DEFAULT '',
    supplier_id BIGINT        NOT NULL,
    amount      DECIMAL(18,2) NOT NULL,
    paid_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
    due_date    DATE          NULL,
    status      TINYINT       NOT NULL DEFAULT 0 COMMENT '0未付款 1部分付款 2已付清 3已作废',
    deleted     TINYINT       NOT NULL DEFAULT 0,
    create_by   BIGINT        NOT NULL DEFAULT 0,
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT        NOT NULL DEFAULT 0,
    update_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ap_no (ap_no),
    KEY idx_supplier_status (supplier_id, status)
) ENGINE=InnoDB COMMENT='应付';

CREATE TABLE IF NOT EXISTS fin_settlement (
    id          BIGINT        NOT NULL,
    settle_no   VARCHAR(40)   NOT NULL,
    settle_type TINYINT       NOT NULL COMMENT '1收款 2付款',
    partner_id  BIGINT        NOT NULL,
    settle_date DATE          NOT NULL,
    amount      DECIMAL(18,2) NOT NULL,
    method      VARCHAR(32)   NOT NULL DEFAULT 'BANK' COMMENT 'BANK/CASH/OTHER',
    status      TINYINT       NOT NULL DEFAULT 0 COMMENT '0草稿 1已确认 2已核销 3已作废',
    remark      VARCHAR(255)  NOT NULL DEFAULT '',
    deleted     TINYINT       NOT NULL DEFAULT 0,
    create_by   BIGINT        NOT NULL DEFAULT 0,
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT        NOT NULL DEFAULT 0,
    update_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_settle_no (settle_no),
    KEY idx_partner_date (partner_id, settle_date)
) ENGINE=InnoDB COMMENT='收付款单';

CREATE TABLE IF NOT EXISTS fin_write_off (
    id            BIGINT        NOT NULL,
    write_off_no  VARCHAR(40)   NOT NULL,
    settle_id     BIGINT        NOT NULL,
    target_type   TINYINT       NOT NULL COMMENT '1应收 2应付',
    partner_id    BIGINT        NOT NULL,
    amount        DECIMAL(18,2) NOT NULL,
    write_off_date DATE         NOT NULL,
    status        TINYINT       NOT NULL DEFAULT 1 COMMENT '1已核销 2已反核销',
    create_by     BIGINT        NOT NULL DEFAULT 0,
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT        NOT NULL DEFAULT 0,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_write_off_no (write_off_no),
    KEY idx_settle (settle_id)
) ENGINE=InnoDB COMMENT='核销记录';

CREATE TABLE IF NOT EXISTS fin_write_off_line (
    id          BIGINT        NOT NULL,
    write_off_id BIGINT       NOT NULL,
    target_id   BIGINT        NOT NULL COMMENT '应收/应付单据ID',
    amount      DECIMAL(18,2) NOT NULL,
    line_no     INT           NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_write_off_line (write_off_id, line_no)
) ENGINE=InnoDB COMMENT='核销明细';

CREATE TABLE IF NOT EXISTS msg_outbox (
    id             BIGINT       NOT NULL,
    biz_type       VARCHAR(32)  NOT NULL COMMENT '业务类型，如 SAL_OUTBOUND / PUR_INBOUND',
    biz_doc_no     VARCHAR(64)  NOT NULL,
    action         VARCHAR(32)  NOT NULL COMMENT 'confirm / increase / release',
    payload        TEXT         NOT NULL COMMENT 'JSON：目标服务、参数、幂等键',
    status         TINYINT      NOT NULL DEFAULT 0 COMMENT '0待投递 1成功 2死信',
    retry_count    INT          NOT NULL DEFAULT 0,
    next_retry_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error     VARCHAR(500) NOT NULL DEFAULT '',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_outbox (biz_type, biz_doc_no, action),
    KEY idx_status_retry (status, next_retry_time)
) ENGINE=InnoDB COMMENT='本地消息表';
