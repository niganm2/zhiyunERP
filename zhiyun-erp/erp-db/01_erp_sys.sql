-- ============================================================
-- erp_sys · 权限域（erp-platform 服务）
-- 约定：主键由应用雪花算法生成（MyBatis-Plus ASSIGN_ID），不使用自增
--       除日志表外统一带 deleted 逻辑删除标记
--       不使用外键，跨表一致性由应用层保证
-- ============================================================
SET NAMES utf8mb4;
USE erp_sys;

CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT       NOT NULL COMMENT '主键',
    username    VARCHAR(64)  NOT NULL COMMENT '登录名，删除时改写为 {username}_del_{时间戳}',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 密文',
    nickname    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '姓名',
    dept_id     BIGINT       NOT NULL DEFAULT 0 COMMENT '部门ID',
    email       VARCHAR(128) NOT NULL DEFAULT '',
    phone       VARCHAR(32)  NOT NULL DEFAULT '',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1正常 0停用',
    remark      VARCHAR(255) NOT NULL DEFAULT '',
    deleted     TINYINT      NOT NULL DEFAULT 0,
    create_by   BIGINT       NOT NULL DEFAULT 0,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT       NOT NULL DEFAULT 0,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_dept (dept_id)
) ENGINE=InnoDB COMMENT='用户';

CREATE TABLE IF NOT EXISTS sys_role (
    id          BIGINT       NOT NULL,
    role_key    VARCHAR(64)  NOT NULL COMMENT '角色标识，如 admin/purchase',
    role_name   VARCHAR(64)  NOT NULL,
    data_scope  TINYINT      NOT NULL DEFAULT 1 COMMENT '1全部 2本部门 3本人',
    sort        INT          NOT NULL DEFAULT 0,
    status      TINYINT      NOT NULL DEFAULT 1,
    remark      VARCHAR(255) NOT NULL DEFAULT '',
    deleted     TINYINT      NOT NULL DEFAULT 0,
    create_by   BIGINT       NOT NULL DEFAULT 0,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT       NOT NULL DEFAULT 0,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_key (role_key)
) ENGINE=InnoDB COMMENT='角色';

CREATE TABLE IF NOT EXISTS sys_user_role (
    id      BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id),
    KEY idx_role (role_id)
) ENGINE=InnoDB COMMENT='用户角色关联';

CREATE TABLE IF NOT EXISTS sys_menu (
    id          BIGINT       NOT NULL,
    parent_id   BIGINT       NOT NULL DEFAULT 0,
    menu_name   VARCHAR(64)  NOT NULL,
    menu_type   CHAR(1)      NOT NULL COMMENT 'M目录 C菜单 F按钮',
    path        VARCHAR(128) NOT NULL DEFAULT '' COMMENT '前端路由',
    component   VARCHAR(128) NOT NULL DEFAULT '' COMMENT '组件路径',
    perms       VARCHAR(128) NOT NULL DEFAULT '' COMMENT '权限标识，如 system:user:list',
    icon        VARCHAR(64)  NOT NULL DEFAULT '',
    sort        INT          NOT NULL DEFAULT 0,
    visible     TINYINT      NOT NULL DEFAULT 1,
    status      TINYINT      NOT NULL DEFAULT 1,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    create_by   BIGINT       NOT NULL DEFAULT 0,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT       NOT NULL DEFAULT 0,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_parent (parent_id)
) ENGINE=InnoDB COMMENT='菜单与按钮权限';

CREATE TABLE IF NOT EXISTS sys_role_menu (
    id      BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    menu_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_menu (role_id, menu_id),
    KEY idx_menu (menu_id)
) ENGINE=InnoDB COMMENT='角色菜单关联';

CREATE TABLE IF NOT EXISTS sys_dept (
    id          BIGINT       NOT NULL,
    parent_id   BIGINT       NOT NULL DEFAULT 0,
    dept_name   VARCHAR(64)  NOT NULL,
    leader      VARCHAR(64)  NOT NULL DEFAULT '',
    phone       VARCHAR(32)  NOT NULL DEFAULT '',
    sort        INT          NOT NULL DEFAULT 0,
    status      TINYINT      NOT NULL DEFAULT 1,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    create_by   BIGINT       NOT NULL DEFAULT 0,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT       NOT NULL DEFAULT 0,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_parent (parent_id)
) ENGINE=InnoDB COMMENT='部门';

CREATE TABLE IF NOT EXISTS sys_dict_type (
    id          BIGINT       NOT NULL,
    dict_type   VARCHAR(80)  NOT NULL COMMENT '字典类型，如 erp_doc_status',
    dict_name   VARCHAR(80)  NOT NULL,
    status      TINYINT      NOT NULL DEFAULT 1,
    remark      VARCHAR(255) NOT NULL DEFAULT '',
    deleted     TINYINT      NOT NULL DEFAULT 0,
    create_by   BIGINT       NOT NULL DEFAULT 0,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT       NOT NULL DEFAULT 0,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_type (dict_type)
) ENGINE=InnoDB COMMENT='字典类型';

CREATE TABLE IF NOT EXISTS sys_dict_data (
    id          BIGINT       NOT NULL,
    dict_type   VARCHAR(80)  NOT NULL,
    dict_label  VARCHAR(80)  NOT NULL,
    dict_value  VARCHAR(40)  NOT NULL,
    sort        INT          NOT NULL DEFAULT 0,
    css_class   VARCHAR(64)  NOT NULL DEFAULT '',
    is_default  TINYINT      NOT NULL DEFAULT 0,
    status      TINYINT      NOT NULL DEFAULT 1,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    create_by   BIGINT       NOT NULL DEFAULT 0,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   BIGINT       NOT NULL DEFAULT 0,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_type_value (dict_type, dict_value),
    KEY idx_type (dict_type)
) ENGINE=InnoDB COMMENT='字典数据';

CREATE TABLE IF NOT EXISTS sys_oper_log (
    id          BIGINT       NOT NULL,
    module      VARCHAR(64)  NOT NULL DEFAULT '',
    oper_type   VARCHAR(32)  NOT NULL DEFAULT '' COMMENT 'INSERT/UPDATE/DELETE/AUDIT/EXPORT',
    method      VARCHAR(200) NOT NULL DEFAULT '',
    request_uri VARCHAR(255) NOT NULL DEFAULT '',
    oper_ip     VARCHAR(64)  NOT NULL DEFAULT '',
    oper_name   VARCHAR(64)  NOT NULL DEFAULT '',
    params      TEXT         NULL,
    result      TEXT         NULL,
    cost_time   BIGINT       NOT NULL DEFAULT 0 COMMENT '毫秒',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1成功 0失败',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_create_time (create_time),
    KEY idx_oper_name (oper_name)
) ENGINE=InnoDB COMMENT='操作日志';
