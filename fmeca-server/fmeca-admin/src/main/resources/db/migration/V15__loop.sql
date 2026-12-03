-- =====================================================================
-- V15__loop.sql  M6-01 试运行与数据闭环（FR-9）
-- 内容：tr_trial（试运行与数据记录，21 列语义，7 类记录类型）
-- 设计来源：docs/02 §4.5（照抄不改列）
-- 铁律：已执行脚本只读，不可再修改
-- =====================================================================

-- 25. 试运行与数据
CREATE TABLE IF NOT EXISTS tr_trial (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  record_no   VARCHAR(32) NOT NULL,
  equipment_id BIGINT UNSIGNED NOT NULL,
  fm_no       VARCHAR(24) DEFAULT NULL,
  rcm_no      VARCHAR(24) DEFAULT NULL,
  st_no       VARCHAR(24) DEFAULT NULL,
  doc_no      VARCHAR(32) DEFAULT NULL,
  record_type VARCHAR(16) NOT NULL COMMENT 'PILOT/FAULT/TREND/FALSE_ALARM/MISS/MANHOUR/CYCLE_REVIEW',
  record_date DATE NOT NULL,
  run_hours   DECIMAL(12,1) DEFAULT NULL,
  condition_desc VARCHAR(200) DEFAULT NULL,
  phenomenon  TEXT NOT NULL,
  measure_value DECIMAL(12,3) DEFAULT NULL,
  measure_unit VARCHAR(16) DEFAULT NULL,
  warn_lead_time VARCHAR(50) DEFAULT NULL,
  fault_impact VARCHAR(300) DEFAULT NULL,
  root_cause  TEXT,
  action_taken TEXT,
  hit_flag    TINYINT UNSIGNED DEFAULT NULL COMMENT '1命中 0未命中',
  man_hours   DECIMAL(8,2) DEFAULT NULL,
  cost        DECIMAL(12,2) DEFAULT NULL,
  source_ref  VARCHAR(100) DEFAULT NULL COMMENT '数据来源/工单号',
  reviewer_id BIGINT UNSIGNED DEFAULT NULL,
  writeback_conclusion TEXT,
  review_date DATE DEFAULT NULL,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_trial_no (factory_id, record_no),
  KEY idx_trial_st (factory_id, st_no, record_date),
  KEY idx_trial_type (factory_id, record_type, record_date),
  CONSTRAINT ck_trial_type CHECK (record_type IN
    ('PILOT','FAULT','TREND','FALSE_ALARM','MISS','MANHOUR','CYCLE_REVIEW'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='试运行与数据记录';
