-- =====================================================================
-- V11__rcm.sql  RCM 决策与策略周期（M3-02）
--
-- DDL 见 docs/02-数据模型与状态机设计.md §4.2（9/10/11 三表），逐字落地。
-- V10 已由 BOM 系统层占用，本阶段从 V11 起（见 02 §9.1）。
-- 命名/约束要点：
--   1) uk_rcm_fm 一条失效模式一个 RCM；uk_st_no 策略编号唯一；
--   2) ck_rcm_strategy 固定 9 项策略字典，ck_st_unit 固定 10 种周期单位；
--   3) ck_st_cycle 周期值 > 0；
--   4) 审计字段齐全，util 由 MetaObjectHandler 注入（实体需带 @TableField(fill)）。
-- =====================================================================

-- 9. RCM 决策
CREATE TABLE IF NOT EXISTS rcm_decision (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id    BIGINT UNSIGNED NOT NULL,
  rcm_no        VARCHAR(24) NOT NULL,
  fm_id         BIGINT UNSIGNED NOT NULL,
  fm_no         VARCHAR(24) NOT NULL,
  equipment_id  BIGINT UNSIGNED NOT NULL,
  component_id  BIGINT UNSIGNED NOT NULL,
  func_std_snapshot TEXT NOT NULL COMMENT '功能/性能标准快照',
  failure_mode_snapshot TEXT NOT NULL,
  consequence_type VARCHAR(16) NOT NULL COMMENT 'HIDDEN/SAFETY/ENV/OPS/QUALITY/NON_OPS/COMBO',
  safety_env_consequence VARCHAR(8) NOT NULL DEFAULT 'N' COMMENT 'Y/N/TBC',
  hidden_function VARCHAR(8) NOT NULL DEFAULT 'N' COMMENT 'Y/N/TBC；=Y 时要求 D≥8 且必须功能测试',
  detectable_sign VARCHAR(8) NOT NULL DEFAULT 'N',
  pf_interval   VARCHAR(50) NOT NULL COMMENT 'P-F间隔（含单位）',
  pf_basis      TEXT COMMENT 'P-F 依据',
  state_task_applicable VARCHAR(8) NOT NULL COMMENT 'Y/N/VFY',
  state_task_desc TEXT,
  restore_task_applicable VARCHAR(8) NOT NULL COMMENT 'Y/N/VFY',
  restore_task_desc TEXT,
  replace_task_applicable VARCHAR(8) NOT NULL COMMENT 'Y/N/VFY',
  replace_task_desc TEXT,
  hidden_test_req TEXT,
  no_task_disposal TEXT COMMENT '无适用主动任务时的处置',
  final_strategy VARCHAR(24) NOT NULL COMMENT 'STATE_MON/PERIODIC_INSPECT/PERIODIC_RESTORE/PERIODIC_REPLACE/HIDDEN_TEST/RUN_TO_FAIL(模板用语"故障后维修")/DESIGN_CHANGE/COMBO/TO_REVIEW，共 9 项，同 01 FR-4.6',
  strategy_basis TEXT NOT NULL,
  task_nos      VARCHAR(200) DEFAULT NULL COMMENT '下游任务编号，回填',
  init_cycle    VARCHAR(100) NOT NULL COMMENT '初始周期/触发条件',
  cycle_basis   TEXT NOT NULL,
  verify_metric TEXT NOT NULL,
  review_result VARCHAR(16) DEFAULT NULL,
  reviewer_id   BIGINT UNSIGNED DEFAULT NULL,
  review_date   DATE DEFAULT NULL,
  status        VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_rcm_no (factory_id, rcm_no),
  UNIQUE KEY uk_rcm_fm (factory_id, fm_id) COMMENT '一条失效模式一个RCM',
  KEY idx_rcm_eq (factory_id, equipment_id),
  KEY idx_rcm_status (factory_id, status),
  CONSTRAINT ck_rcm_strategy CHECK (final_strategy IN
    ('STATE_MON','PERIODIC_INSPECT','PERIODIC_RESTORE','PERIODIC_REPLACE','HIDDEN_TEST',
     'RUN_TO_FAIL','DESIGN_CHANGE','COMBO','TO_REVIEW'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='RCM决策';

-- 10. 策略与周期
CREATE TABLE IF NOT EXISTS rcm_strategy (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id    BIGINT UNSIGNED NOT NULL,
  st_no         VARCHAR(24) NOT NULL COMMENT 'ST-001',
  rcm_id        BIGINT UNSIGNED NOT NULL,
  rcm_no        VARCHAR(24) NOT NULL,
  fm_no         VARCHAR(24) NOT NULL,
  equipment_id  BIGINT UNSIGNED NOT NULL,
  task_type     VARCHAR(24) NOT NULL COMMENT 'STATE_MON/PERIODIC_INSPECT/PERIODIC_RESTORE/PERIODIC_REPLACE/FUNCTION_TEST/LUBE/MODIFY/RUN_TO_FAIL',
  task_name     VARCHAR(100) NOT NULL,
  target_point  VARCHAR(100) NOT NULL,
  applicable    VARCHAR(8) NOT NULL COMMENT 'Y/N/VFY',
  effective_basis TEXT NOT NULL,
  cycle_unit    VARCHAR(16) NOT NULL COMMENT 'SHIFT/DAY/WEEK/MONTH/QUARTER/YEAR/RUN_HOUR/CYCLE_COUNT/EVENT/STATE',
  cycle_value   DECIMAL(10,2) NOT NULL,
  cycle_basis   TEXT NOT NULL,
  pf_interval   VARCHAR(50) NOT NULL,
  warn_window_enough VARCHAR(8) NOT NULL COMMENT 'Y/N/VFY；N 不可提交',
  pilot_cycle   DECIMAL(10,2) DEFAULT NULL,
  verify_metric TEXT NOT NULL,
  verify_target TEXT NOT NULL,
  verify_result TEXT,
  adjusted_cycle DECIMAL(10,2) DEFAULT NULL,
  post_id       BIGINT UNSIGNED DEFAULT NULL,
  approver_id   BIGINT UNSIGNED DEFAULT NULL,
  approve_date  DATE DEFAULT NULL,
  status        VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  remark        TEXT,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_st_no (factory_id, st_no),
  KEY idx_st_rcm (rcm_id),
  KEY idx_st_eq (factory_id, equipment_id, status),
  CONSTRAINT ck_st_cycle CHECK (cycle_value > 0),
  CONSTRAINT ck_st_unit CHECK (cycle_unit IN
    ('SHIFT','DAY','WEEK','MONTH','QUARTER','YEAR','RUN_HOUR','CYCLE_COUNT','EVENT','STATE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='策略与周期';

-- 11. 周期变更历史
CREATE TABLE IF NOT EXISTS strategy_cycle_hist (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  strategy_id BIGINT UNSIGNED NOT NULL,
  old_cycle   DECIMAL(10,2) DEFAULT NULL,
  new_cycle   DECIMAL(10,2) NOT NULL,
  cycle_unit  VARCHAR(16) NOT NULL,
  reason      TEXT NOT NULL,
  source      VARCHAR(16) NOT NULL COMMENT 'PILOT/TRIAL/REVIEW/MANUAL',
  changed_by  BIGINT UNSIGNED NOT NULL,
  changed_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_cycle_st (strategy_id, changed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='周期变更历史';
