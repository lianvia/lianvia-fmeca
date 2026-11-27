-- =====================================================================
-- V6__loop_criteria.sql  判据库（M1-05）
-- 三张全局表（factory_id=0，租户拦截器已排除 sod_*）
-- 判据与纪律文本由 R__sod_seed.sql 灌入，本脚本只建结构
-- =====================================================================

-- 1. 判据库版本
CREATE TABLE IF NOT EXISTS sod_version (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '0=全局',
  version     VARCHAR(16) NOT NULL COMMENT 'SOD-1.0',
  effective_date DATE NOT NULL,
  approved_by BIGINT UNSIGNED DEFAULT NULL,
  change_note TEXT,
  is_active   TINYINT UNSIGNED NOT NULL DEFAULT 1,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_sod_ver (factory_id, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SOD判据库版本';

-- 2. S/O/D 判据（30 条 × 版本）
CREATE TABLE IF NOT EXISTS sod_criteria (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  version_id  BIGINT UNSIGNED NOT NULL,
  kind        CHAR(1) NOT NULL COMMENT 'S/O/D',
  score       TINYINT UNSIGNED NOT NULL,
  level_name  VARCHAR(32) NOT NULL,
  action_req  VARCHAR(200) DEFAULT NULL,
  criteria    TEXT NOT NULL COMMENT '判定标准',
  example     TEXT COMMENT '典型设备场景',
  evidence_req TEXT COMMENT '取证要求',
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_sod_item (version_id, kind, score),
  CONSTRAINT ck_sod_kind CHECK (kind IN ('S','O','D')),
  CONSTRAINT ck_sod_score CHECK (score BETWEEN 1 AND 10)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='S/O/D判据';

-- 3. 打分纪律 R1~R14
CREATE TABLE IF NOT EXISTS sod_rule (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  version_id  BIGINT UNSIGNED NOT NULL,
  rule_no     VARCHAR(8) NOT NULL COMMENT 'R1~R14',
  topic       VARCHAR(64) NOT NULL,
  applies_to  VARCHAR(32) NOT NULL COMMENT 'N/O/P/Y/Z/AA/V/U/M/K',
  requirement TEXT NOT NULL,
  common_error TEXT,
  enforcement VARCHAR(8) NOT NULL DEFAULT 'HINT' COMMENT 'FORCE/HINT/MANUAL',
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_rule (version_id, rule_no),
  CONSTRAINT ck_rule_enf CHECK (enforcement IN ('FORCE','HINT','MANUAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='打分纪律';
