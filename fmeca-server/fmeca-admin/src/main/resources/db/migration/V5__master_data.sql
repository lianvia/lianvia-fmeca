-- =====================================================================
-- V5__master_data.sql  主数据表（M1）
-- md_workshop 已在 V3 建立、V4 增加 enabled，此处不再重复；
-- 本脚本补齐设备 / 部件 / 岗位三张表，DDL 见 docs/02 §4.1。
-- =====================================================================

-- 1. 设备
CREATE TABLE IF NOT EXISTS md_equipment (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id      BIGINT UNSIGNED NOT NULL,
  eq_no           VARCHAR(24)  NOT NULL COMMENT 'EQ-{产线}-{3位}',
  eq_name         VARCHAR(100) NOT NULL,
  manufacturer    VARCHAR(100) DEFAULT NULL,
  model_spec      VARCHAR(100) DEFAULT NULL,
  serial_no       VARCHAR(100) DEFAULT NULL,
  location        VARCHAR(100) DEFAULT NULL,
  workshop_id     BIGINT UNSIGNED DEFAULT NULL COMMENT '所属工位（md_workshop.node_level=3）',
  function_desc   TEXT NOT NULL COMMENT '设备功能',
  perf_std        TEXT NOT NULL COMMENT '性能标准（可判定）',
  criticality     VARCHAR(8)   NOT NULL DEFAULT 'MID' COMMENT 'HIGH/MID/LOW',
  run_hours       DECIMAL(12,1) DEFAULT NULL,
  run_source      VARCHAR(16)  DEFAULT 'MANUAL' COMMENT 'METER/MANUAL/EVENT',
  load_condition  TEXT,
  env_condition   TEXT,
  consequence_desc TEXT COMMENT '安全/质量/环境后果',
  source_doc      TEXT COMMENT '资料来源（文件号+版本）',
  walkthrough_date DATE DEFAULT NULL,
  team            VARCHAR(200) DEFAULT NULL,
  prepared_by     BIGINT UNSIGNED DEFAULT NULL,
  doc_version     VARCHAR(20)  DEFAULT NULL,
  prepared_date   DATE DEFAULT NULL,
  review_date     DATE DEFAULT NULL,
  commission_date DATE NOT NULL COMMENT '投运日期（新设备 O≠1 校验输入，不允许为空）',
  eam_eq_no       VARCHAR(50)  DEFAULT NULL COMMENT '外部 EAM 编号（本期仅对照）',
  remark          TEXT,
  status          VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/CONFIRMED/DISABLED',
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_eq_no (factory_id, eq_no),
  KEY idx_eq_ws (factory_id, workshop_id),
  KEY idx_eq_status (factory_id, status, deleted),
  KEY idx_eq_eam (factory_id, eam_eq_no),
  CONSTRAINT ck_eq_criticality CHECK (criticality IN ('HIGH','MID','LOW')),
  CONSTRAINT ck_eq_status CHECK (status IN ('DRAFT','CONFIRMED','DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备档案';

-- 2. 部件
CREATE TABLE IF NOT EXISTS md_component (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id   BIGINT UNSIGNED NOT NULL,
  cmp_no       VARCHAR(24) NOT NULL COMMENT 'CMP-{产线}-{3位}',
  equipment_id BIGINT UNSIGNED NOT NULL,
  workshop_id  BIGINT UNSIGNED DEFAULT NULL,
  cmp_category VARCHAR(32) DEFAULT NULL,
  function_desc TEXT NOT NULL,
  perf_std     TEXT NOT NULL,
  position_no  VARCHAR(100) NOT NULL COMMENT '位号/安装位置',
  manufacturer VARCHAR(100) DEFAULT NULL,
  model_spec   VARCHAR(100) DEFAULT NULL,
  quantity     INT NOT NULL DEFAULT 1,
  criticality  VARCHAR(8) NOT NULL DEFAULT 'MID',
  run_hours    DECIMAL(12,1) DEFAULT NULL,
  special_cond TEXT,
  source_doc   TEXT NOT NULL,
  confirmed_by BIGINT UNSIGNED DEFAULT NULL,
  confirmed_date DATE DEFAULT NULL,
  remark       TEXT,
  status       VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/CONFIRMED/DISABLED',
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_cmp_no (factory_id, cmp_no),
  KEY idx_cmp_eq (factory_id, equipment_id, deleted),
  KEY idx_cmp_pos (factory_id, equipment_id, position_no),
  CONSTRAINT ck_cmp_criticality CHECK (criticality IN ('HIGH','MID','LOW'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备部件';

-- 3. 责任岗位
CREATE TABLE IF NOT EXISTS md_post (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  post_code   VARCHAR(32) NOT NULL,
  post_name   VARCHAR(64) NOT NULL,
  sort_no     INT NOT NULL DEFAULT 0,
  enabled     TINYINT UNSIGNED NOT NULL DEFAULT 1,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_post_code (factory_id, post_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='责任岗位';
