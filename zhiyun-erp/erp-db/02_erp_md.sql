-- ============================================================
-- erp_md · 主数据域（erp-platform 服务）
-- ============================================================
SET NAMES utf8mb4;
USE erp_md;

CREATE TABLE IF NOT EXISTS md_unit (
    id          BIGINT       NOT NULL,
    unit_code   VARCHAR(20)  NOT NULL COMMENT '单位编码，如 PCS/KG',
    unit_name   VARCHAR(32)  NOT NULL,
    qty_scale   TINYINT      NOT NULL DEFAULT 0 COMMENT '数量小数位',
    status      TINYINT      NOT NULL DEFAULT 1,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    create_by   BIGINT       NOT NULL DEFAULT 0,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT       NOT NULL DEFAULT 0,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_unit_code (unit_code)
) ENGINE=InnoDB COMMENT='计量单位';

CREATE TABLE IF NOT EXISTS md_material_category (
    id            BIGINT       NOT NULL,
    parent_id     BIGINT       NOT NULL DEFAULT 0,
    category_code VARCHAR(40)  NOT NULL,
    category_name VARCHAR(64)  NOT NULL,
    sort          INT          NOT NULL DEFAULT 0,
    status        TINYINT      NOT NULL DEFAULT 1,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    create_by     BIGINT       NOT NULL DEFAULT 0,
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT       NOT NULL DEFAULT 0,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (category_code),
    KEY idx_parent (parent_id)
) ENGINE=InnoDB COMMENT='物料分类（树）';

CREATE TABLE IF NOT EXISTS md_material (
    id            BIGINT        NOT NULL,
    material_code VARCHAR(64)   NOT NULL COMMENT '物料编码，逻辑删除时改写为 {code}_del_{时间戳}',
    material_name VARCHAR(128)  NOT NULL,
    category_id   BIGINT        NOT NULL DEFAULT 0,
    unit_id       BIGINT        NOT NULL DEFAULT 0,
    material_type TINYINT       NOT NULL DEFAULT 1 COMMENT '1原材料 2半成品 3成品 4外购件',
    spec          VARCHAR(128)  NOT NULL DEFAULT '',
    safety_stock  DECIMAL(18,4) NOT NULL DEFAULT 0,
    avg_cost      DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '移动加权平均成本',
    standard_cost DECIMAL(18,4) NOT NULL DEFAULT 0,
    status        TINYINT       NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    version       INT           NOT NULL DEFAULT 0 COMMENT 'avg_cost 乐观锁',
    remark        VARCHAR(255)  NOT NULL DEFAULT '',
    deleted       TINYINT       NOT NULL DEFAULT 0,
    create_by     BIGINT        NOT NULL DEFAULT 0,
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT        NOT NULL DEFAULT 0,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_material_code (material_code),
    KEY idx_category (category_id),
    KEY idx_name (material_name)
) ENGINE=InnoDB COMMENT='物料档案';

CREATE TABLE IF NOT EXISTS md_bom (
    id             BIGINT       NOT NULL,
    bom_code       VARCHAR(64)  NOT NULL,
    material_id    BIGINT       NOT NULL COMMENT '父件（产出物料）',
    bom_version    VARCHAR(32)  NOT NULL DEFAULT 'V1',
    effective_date DATE         NOT NULL,
    status         TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    remark         VARCHAR(255) NOT NULL DEFAULT '',
    deleted        TINYINT      NOT NULL DEFAULT 0,
    create_by      BIGINT       NOT NULL DEFAULT 0,
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      BIGINT       NOT NULL DEFAULT 0,
    update_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_bom_code (bom_code),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='BOM 主表';

CREATE TABLE IF NOT EXISTS md_bom_line (
    id          BIGINT        NOT NULL,
    bom_id      BIGINT        NOT NULL,
    material_id BIGINT        NOT NULL COMMENT '子件',
    qty_per     DECIMAL(18,4) NOT NULL DEFAULT 1 COMMENT '单位用量',
    loss_rate   DECIMAL(6,4)  NOT NULL DEFAULT 0 COMMENT '损耗率，0.02 表示 2%',
    line_no     INT           NOT NULL DEFAULT 1,
    remark      VARCHAR(255)  NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    UNIQUE KEY uk_bom_line (bom_id, line_no),
    KEY idx_material (material_id)
) ENGINE=InnoDB COMMENT='BOM 子件行';

CREATE TABLE IF NOT EXISTS md_customer (
    id            BIGINT        NOT NULL,
    customer_code VARCHAR(64)   NOT NULL,
    customer_name VARCHAR(128)  NOT NULL,
    contact       VARCHAR(64)   NOT NULL DEFAULT '',
    phone         VARCHAR(32)   NOT NULL DEFAULT '',
    address       VARCHAR(255)  NOT NULL DEFAULT '',
    tax_no        VARCHAR(64)   NOT NULL DEFAULT '',
    credit_limit  DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '信用额度',
    payment_term  INT           NOT NULL DEFAULT 0 COMMENT '账期天数',
    status        TINYINT       NOT NULL DEFAULT 1,
    deleted       TINYINT       NOT NULL DEFAULT 0,
    create_by     BIGINT        NOT NULL DEFAULT 0,
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT        NOT NULL DEFAULT 0,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_customer_code (customer_code),
    KEY idx_name (customer_name)
) ENGINE=InnoDB COMMENT='客户';

CREATE TABLE IF NOT EXISTS md_supplier (
    id            BIGINT        NOT NULL,
    supplier_code VARCHAR(64)   NOT NULL,
    supplier_name VARCHAR(128)  NOT NULL,
    contact       VARCHAR(64)   NOT NULL DEFAULT '',
    phone         VARCHAR(32)   NOT NULL DEFAULT '',
    address       VARCHAR(255)  NOT NULL DEFAULT '',
    tax_no        VARCHAR(64)   NOT NULL DEFAULT '',
    payment_term  INT           NOT NULL DEFAULT 0,
    status        TINYINT       NOT NULL DEFAULT 1,
    deleted       TINYINT       NOT NULL DEFAULT 0,
    create_by     BIGINT        NOT NULL DEFAULT 0,
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT        NOT NULL DEFAULT 0,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_supplier_code (supplier_code),
    KEY idx_name (supplier_name)
) ENGINE=InnoDB COMMENT='供应商';

CREATE TABLE IF NOT EXISTS md_supplier_price (
    id             BIGINT        NOT NULL,
    supplier_id    BIGINT        NOT NULL,
    material_id    BIGINT        NOT NULL,
    price          DECIMAL(18,4) NOT NULL DEFAULT 0,
    tax_rate       DECIMAL(6,4)  NOT NULL DEFAULT 0,
    effective_date DATE          NOT NULL,
    expire_date    DATE          NULL,
    status         TINYINT       NOT NULL DEFAULT 1,
    deleted        TINYINT       NOT NULL DEFAULT 0,
    create_by      BIGINT        NOT NULL DEFAULT 0,
    create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      BIGINT        NOT NULL DEFAULT 0,
    update_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_supplier_material_date (supplier_id, material_id, effective_date)
) ENGINE=InnoDB COMMENT='供应商价格历史';

CREATE TABLE IF NOT EXISTS md_warehouse (
    id             BIGINT       NOT NULL,
    warehouse_code VARCHAR(32)  NOT NULL,
    warehouse_name VARCHAR(64)  NOT NULL,
    address        VARCHAR(255) NOT NULL DEFAULT '',
    manager        VARCHAR(64)  NOT NULL DEFAULT '',
    status         TINYINT      NOT NULL DEFAULT 1,
    deleted        TINYINT      NOT NULL DEFAULT 0,
    create_by      BIGINT       NOT NULL DEFAULT 0,
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      BIGINT       NOT NULL DEFAULT 0,
    update_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_warehouse_code (warehouse_code)
) ENGINE=InnoDB COMMENT='仓库';

CREATE TABLE IF NOT EXISTS md_location (
    id            BIGINT       NOT NULL,
    warehouse_id  BIGINT       NOT NULL,
    location_code VARCHAR(32)  NOT NULL,
    location_name VARCHAR(64)  NOT NULL DEFAULT '',
    status        TINYINT      NOT NULL DEFAULT 1,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    create_by     BIGINT       NOT NULL DEFAULT 0,
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by     BIGINT       NOT NULL DEFAULT 0,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_warehouse_location (warehouse_id, location_code)
) ENGINE=InnoDB COMMENT='仓位';
