-- =====================================================================
-- V3__factory_domain.sql  工厂数据域（M0-05）
-- 内容：md_factory（工厂）/ sys_user_factory（用户可访问工厂）/ md_workshop（产线·系统·工位）
-- 说明：md_workshop 是本阶段用于验证 factory_id 行级隔离的首个业务表，M1 继续扩展
-- =====================================================================

CREATE TABLE IF NOT EXISTS md_factory (
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    factory_code VARCHAR(16)  NOT NULL,
    factory_name VARCHAR(100) NOT NULL,
    short_name   VARCHAR(32)  DEFAULT NULL,
    contact      VARCHAR(64)  DEFAULT NULL,
    remark       TEXT,
    enabled      TINYINT UNSIGNED NOT NULL DEFAULT 1,
    rev          INT UNSIGNED NOT NULL DEFAULT 0,
    deleted      TINYINT UNSIGNED NOT NULL DEFAULT 0,
    created_by   BIGINT UNSIGNED NOT NULL,
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by   BIGINT UNSIGNED NOT NULL,
    updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_factory_code (factory_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='工厂';

-- 用户可访问工厂（授权）
CREATE TABLE IF NOT EXISTS sys_user_factory (
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id    BIGINT UNSIGNED NOT NULL,
    factory_id BIGINT UNSIGNED NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_factory (user_id, factory_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户可访问工厂';

-- 产线/系统/工位（自关联三级）
CREATE TABLE IF NOT EXISTS md_workshop (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    factory_id  BIGINT UNSIGNED NOT NULL,
    parent_id   BIGINT UNSIGNED NOT NULL DEFAULT 0,
    node_level  TINYINT UNSIGNED NOT NULL COMMENT '1产线 2系统 3工位',
    node_code   VARCHAR(32)  NOT NULL,
    node_name   VARCHAR(100) NOT NULL,
    sort_no     INT NOT NULL DEFAULT 0,
    rev         INT UNSIGNED NOT NULL DEFAULT 0,
    deleted     TINYINT UNSIGNED NOT NULL DEFAULT 0,
    created_by  BIGINT UNSIGNED NOT NULL,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by  BIGINT UNSIGNED NOT NULL,
    updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ws_code (factory_id, node_code),
    KEY idx_ws_parent (factory_id, parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='产线/系统/工位';

-- 开发基线：两个工厂 + admin 同时授权，用于隔离验证
INSERT INTO md_factory (id, factory_code, factory_name, short_name, enabled, created_by, updated_by)
VALUES (1, 'PK', '主厂', '主厂', 1, 0, 0),
       (2, 'FB', '分厂B', 'B厂', 1, 0, 0)
ON DUPLICATE KEY UPDATE factory_name = VALUES(factory_name);

INSERT INTO sys_user_factory (user_id, factory_id)
VALUES (1, 1), (1, 2)
ON DUPLICATE KEY UPDATE factory_id = VALUES(factory_id);
