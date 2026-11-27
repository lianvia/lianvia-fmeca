-- =====================================================================
-- V7__template_lib.sql  标准模板库（M1-06）
-- 五张模板表（factory_id=0 为全局共享模板，租户拦截器已排除 tpl_*）
-- 与 docs/02 §4.6.2 一致；种子见 R__tpl_seed.sql
-- 本卡只建表与种子，模板管理界面放 M6
-- =====================================================================

-- 35. 模板包
CREATE TABLE IF NOT EXISTS tpl_package (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '0=全局共享模板',
  tpl_no      VARCHAR(32) NOT NULL,
  tpl_name    VARCHAR(200) NOT NULL,
  eq_category VARCHAR(64) NOT NULL COMMENT '设备类别，如“减速机”',
  eq_model    VARCHAR(100) DEFAULT NULL COMMENT '留空=通用',
  version     VARCHAR(16) NOT NULL DEFAULT '1.0',
  status      VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/DISABLED',
  source_type VARCHAR(16) NOT NULL COMMENT 'INDUSTRY/VENDOR/SELF',
  source_doc  VARCHAR(300) DEFAULT NULL,
  approved_by BIGINT UNSIGNED DEFAULT NULL,
  approve_date DATE DEFAULT NULL,
  item_fmea_cnt INT UNSIGNED NOT NULL DEFAULT 0,
  item_std_cnt  INT UNSIGNED NOT NULL DEFAULT 0,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tpl (factory_id, tpl_no, version),
  KEY idx_tpl_cat (eq_category, status),
  CONSTRAINT ck_tpl_status CHECK (status IN ('DRAFT','PUBLISHED','DISABLED')),
  CONSTRAINT ck_tpl_source CHECK (source_type IN ('INDUSTRY','VENDOR','SELF'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模板包';

-- 36. 模板失效模式（建议 S/O/D，套用后必须人工复核）
CREATE TABLE IF NOT EXISTS tpl_fmea (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id    BIGINT UNSIGNED NOT NULL DEFAULT 0,
  package_id    BIGINT UNSIGNED NOT NULL,
  seq_no        INT NOT NULL,
  function_desc TEXT NOT NULL,
  perf_std      TEXT NOT NULL,
  function_failure TEXT NOT NULL,
  failure_mode  TEXT NOT NULL,
  failure_cause TEXT NOT NULL,
  local_effect  TEXT NOT NULL,
  final_effect  TEXT NOT NULL,
  severe_consequence VARCHAR(8) NOT NULL DEFAULT 'N',
  suggest_s     TINYINT UNSIGNED DEFAULT NULL COMMENT '建议值，套用后须复核',
  suggest_o     TINYINT UNSIGNED DEFAULT NULL,
  suggest_d     TINYINT UNSIGNED DEFAULT NULL,
  rec_strategy  VARCHAR(24) DEFAULT NULL,
  score_hint    TEXT COMMENT '评分提示（取证来源建议）',
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tpl_fmea (package_id, seq_no),
  CONSTRAINT ck_tpl_score CHECK ((suggest_s IS NULL OR suggest_s BETWEEN 1 AND 10)
    AND (suggest_o IS NULL OR suggest_o BETWEEN 1 AND 10)
    AND (suggest_d IS NULL OR suggest_d BETWEEN 1 AND 10))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模板失效模式';

-- 37. 模板标准项（四类标准的公共子集 + {{占位符}}）
CREATE TABLE IF NOT EXISTS tpl_std (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL DEFAULT 0,
  package_id  BIGINT UNSIGNED NOT NULL,
  seq_no      INT NOT NULL,
  std_type    VARCHAR(16) NOT NULL COMMENT 'INSPECT/PATROL/LUBE/PM',
  item_name   VARCHAR(200) NOT NULL,
  method      VARCHAR(200) DEFAULT NULL,
  judge_text  VARCHAR(300) DEFAULT NULL COMMENT '支持 {{变量}} 占位符',
  lower_limit DECIMAL(12,3) DEFAULT NULL,
  upper_limit DECIMAL(12,3) DEFAULT NULL,
  unit        VARCHAR(16) DEFAULT NULL,
  cycle_hint  VARCHAR(64) DEFAULT NULL,
  post_hint   VARCHAR(64) DEFAULT NULL,
  disposal    TEXT,
  record_req  VARCHAR(300) DEFAULT NULL,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tpl_std (package_id, std_type, seq_no),
  CONSTRAINT ck_tpl_std_type CHECK (std_type IN ('INSPECT','PATROL','LUBE','PM'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模板标准项';

-- 38. 模板 SOP 步骤
CREATE TABLE IF NOT EXISTS tpl_sop (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL DEFAULT 0,
  package_id  BIGINT UNSIGNED NOT NULL,
  tpl_sop_no  VARCHAR(32) NOT NULL,
  step_no     INT NOT NULL,
  activity    TEXT NOT NULL,
  key_point   TEXT,
  process_param VARCHAR(500) DEFAULT NULL,
  accept_std  VARCHAR(300) DEFAULT NULL,
  safety_note TEXT,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tpl_sop (package_id, tpl_sop_no, step_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模板SOP步骤';

-- 39. 模板套用记录（M6 套用时写入）
CREATE TABLE IF NOT EXISTS tpl_apply_log (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  package_id  BIGINT UNSIGNED NOT NULL,
  tpl_version VARCHAR(16) NOT NULL,
  equipment_id BIGINT UNSIGNED NOT NULL,
  applied_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  applied_by  BIGINT UNSIGNED NOT NULL,
  generated_json JSON NOT NULL COMMENT '生成的 FM/ST/SP/PT/LUB/PM 编号清单',
  need_replace_cnt INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '未替换占位符数量',
  status      VARCHAR(16) NOT NULL DEFAULT 'GENERATED' COMMENT 'GENERATED/CONFIRMED/ABANDONED',
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_apply_eq (factory_id, equipment_id),
  KEY idx_apply_tpl (package_id, tpl_version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模板套用记录';
