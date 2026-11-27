-- =====================================================================
-- V2__platform_ext.sql  平台扩展表（M0-04）
-- V1 已执行且只读，故扩展表另起 V2，不修改 V1。
-- 内容：sys_seq / sys_param / sys_audit_log / sys_attachment / sys_dict_factory
-- 约定：InnoDB + utf8mb4 + utf8mb4_0900_ai_ci；表名/字段名小写蛇形
-- =====================================================================

-- 编号序列（产线维度 scope_code；取号见 docs/02 §取号两步）
CREATE TABLE IF NOT EXISTS sys_seq (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    factory_id    BIGINT UNSIGNED NOT NULL,
    seq_key       VARCHAR(32)  NOT NULL COMMENT 'EQ/CMP/FM/RCM/ST/SP/PT/RT/LUB/PM/SOP',
    scope_code    VARCHAR(16)  NOT NULL DEFAULT '' COMMENT '产线码；空=厂内全局序列',
    prefix        VARCHAR(16)  NOT NULL,
    width         TINYINT UNSIGNED NOT NULL DEFAULT 3,
    current_value BIGINT UNSIGNED NOT NULL DEFAULT 0,
    updated_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_seq (factory_id, seq_key, scope_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='编号序列';

-- 业务参数（阈值/开关，带版本）
CREATE TABLE IF NOT EXISTS sys_param (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    factory_id     BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '0=全局默认',
    param_key      VARCHAR(64) NOT NULL COMMENT 'rpn.extreme/rpn.high/rpn.medium/...',
    param_value    JSON NOT NULL,
    version        VARCHAR(16) NOT NULL DEFAULT '1.0',
    effective_date DATE NOT NULL,
    remark         VARCHAR(300) DEFAULT NULL,
    rev            INT UNSIGNED NOT NULL DEFAULT 0,
    deleted        TINYINT UNSIGNED NOT NULL DEFAULT 0,
    created_by     BIGINT UNSIGNED NOT NULL,
    created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by     BIGINT UNSIGNED NOT NULL,
    updated_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_param (factory_id, param_key, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务参数';

-- 审计日志（只增）
CREATE TABLE IF NOT EXISTS sys_audit_log (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    factory_id    BIGINT UNSIGNED NOT NULL,
    biz_type      VARCHAR(32) NOT NULL,
    biz_id        BIGINT UNSIGNED NOT NULL,
    biz_no        VARCHAR(32) DEFAULT NULL,
    action        VARCHAR(24) NOT NULL COMMENT 'CREATE/UPDATE/DELETE/SUBMIT/APPROVE/REJECT/PUBLISH/OBSOLETE/IMPORT/EXPORT',
    before_json   JSON DEFAULT NULL,
    after_json    JSON DEFAULT NULL,
    operator_id   BIGINT UNSIGNED NOT NULL,
    operator_role VARCHAR(24) DEFAULT NULL,
    ip            VARCHAR(64) DEFAULT NULL,
    created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_biz (factory_id, biz_type, biz_id, created_at),
    KEY idx_audit_op (operator_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审计日志（只增）';

-- 附件（本地卷存储，不用 MinIO）
CREATE TABLE IF NOT EXISTS sys_attachment (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    factory_id  BIGINT UNSIGNED NOT NULL,
    biz_type    VARCHAR(32) NOT NULL,
    biz_id      BIGINT UNSIGNED NOT NULL,
    file_name   VARCHAR(200) NOT NULL,
    file_key    VARCHAR(300) NOT NULL COMMENT '本地卷相对路径',
    file_size   BIGINT UNSIGNED NOT NULL,
    mime_type   VARCHAR(100) DEFAULT NULL,
    sha256      CHAR(64) DEFAULT NULL,
    uploaded_by BIGINT UNSIGNED NOT NULL,
    rev         INT UNSIGNED NOT NULL DEFAULT 0,
    deleted     TINYINT UNSIGNED NOT NULL DEFAULT 0,
    created_by  BIGINT UNSIGNED NOT NULL,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by  BIGINT UNSIGNED NOT NULL,
    updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_att_biz (factory_id, biz_type, biz_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='附件';

-- 工厂级字典覆盖（全局 sys_dict_data 之上的差异项）
CREATE TABLE IF NOT EXISTS sys_dict_factory (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    factory_id  BIGINT UNSIGNED NOT NULL,
    dict_type   VARCHAR(100) NOT NULL,
    item_value  VARCHAR(100) NOT NULL,
    item_label  VARCHAR(200) NOT NULL,
    sort_no     INT NOT NULL DEFAULT 0,
    enabled     TINYINT UNSIGNED NOT NULL DEFAULT 1,
    remark      VARCHAR(500) DEFAULT NULL,
    rev         INT UNSIGNED NOT NULL DEFAULT 0,
    deleted     TINYINT UNSIGNED NOT NULL DEFAULT 0,
    created_by  BIGINT UNSIGNED NOT NULL,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by  BIGINT UNSIGNED NOT NULL,
    updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_factory (factory_id, dict_type, item_value)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='工厂级字典覆盖';
