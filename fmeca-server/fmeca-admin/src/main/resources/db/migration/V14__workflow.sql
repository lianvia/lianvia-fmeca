-- =====================================================================
-- V14__workflow.sql  发布批次、检查项、会签与问题台账（M4-01）
--
-- DDL 见 docs/02-数据模型与状态机设计.md §4.4，逐字落地。
-- 6 专业会签（含 PROCESS）+ 1 最终批准（FINAL），见 00 报告 R6。
-- 附加 sys_check_tpl：全局方法基线（15 项），用 sys_ 前缀走租户白名单，
-- 由 R__check_item_seed.sql 播种，批次创建时实例化到 wf_check_item。
-- =====================================================================

CREATE TABLE IF NOT EXISTS sys_check_tpl (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  item_no     INT NOT NULL COMMENT '检查项序号 1~15',
  item_name   VARCHAR(200) NOT NULL,
  judge_std   VARCHAR(500) NOT NULL COMMENT '判定标准/通过条件',
  rev         INT UNSIGNED NOT NULL DEFAULT 0,
  deleted     TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by  BIGINT UNSIGNED NOT NULL DEFAULT 0,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by  BIGINT UNSIGNED NOT NULL DEFAULT 0,
  updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_check_tpl (item_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='方法闭环检查模板（全局基线）';

CREATE TABLE IF NOT EXISTS wf_release_batch (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  batch_no    VARCHAR(32) NOT NULL,
  batch_name  VARCHAR(200) NOT NULL,
  scope_json  JSON NOT NULL COMMENT '设备范围',
  stats_json  JSON DEFAULT NULL COMMENT '12项统计快照',
  status      VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/SIGNING/APPROVING/RELEASED/RETURNED',
  conclusion  VARCHAR(16) DEFAULT NULL COMMENT 'PENDING/RELEASED/RETURNED/VOID',
  conclusion_note TEXT,
  final_approver_id BIGINT UNSIGNED DEFAULT NULL,
  approve_date DATE DEFAULT NULL,
  controlled_location VARCHAR(300) DEFAULT NULL,
  remark      TEXT,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_batch_no (factory_id, batch_no),
  KEY idx_batch_status (factory_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='发布批次';

-- 21. 批次-文档
CREATE TABLE IF NOT EXISTS wf_release_doc (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  batch_id    BIGINT UNSIGNED NOT NULL,
  doc_no      VARCHAR(32) NOT NULL,
  doc_type    VARCHAR(16) NOT NULL,
  version     VARCHAR(16) NOT NULL,
  snapshot_id BIGINT UNSIGNED DEFAULT NULL,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_batch_doc (batch_id, doc_no, version),
  KEY idx_bd_doc (factory_id, doc_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='批次文档关联';

-- 22. 闭环检查项（模板 15 项，按批次实例化）
CREATE TABLE IF NOT EXISTS wf_check_item (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  batch_id    BIGINT UNSIGNED NOT NULL,
  item_no     INT NOT NULL,
  item_name   VARCHAR(200) NOT NULL,
  judge_std   VARCHAR(500) NOT NULL,
  result      VARCHAR(16) NOT NULL DEFAULT 'TBC' COMMENT 'TBC/PASS/FAIL/NA',
  evidence    TEXT,
  owner_id    BIGINT UNSIGNED DEFAULT NULL,
  checked_date DATE DEFAULT NULL,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_check (batch_id, item_no),
  CONSTRAINT ck_check_result CHECK (result IN ('TBC','PASS','FAIL','NA'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='方法闭环检查项';

-- 23. 专业会签
CREATE TABLE IF NOT EXISTS wf_approval (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  batch_id    BIGINT UNSIGNED NOT NULL,
  seq_no      INT NOT NULL,
  discipline  VARCHAR(24) NOT NULL COMMENT 'EQUIP/MAINTAIN/PRODUCTION/PROCESS/QUALITY/SAFETY/FINAL（6 专业会签 + 最终批准）',
  approver_id BIGINT UNSIGNED DEFAULT NULL,
  opinion     TEXT,
  result      VARCHAR(16) NOT NULL DEFAULT 'TBC' COMMENT 'TBC/PASS/PASS_COND/REJECT/NA',
  decided_at  DATETIME DEFAULT NULL,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_approval (batch_id, discipline),
  CONSTRAINT ck_approval_result CHECK (result IN ('TBC','PASS','PASS_COND','REJECT','NA'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专业会签';

-- 24. 未关闭问题
CREATE TABLE IF NOT EXISTS wf_issue (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  batch_id    BIGINT UNSIGNED DEFAULT NULL,
  issue_no    VARCHAR(32) NOT NULL,
  issue_desc  TEXT NOT NULL,
  impact      TEXT NOT NULL,
  owner_id    BIGINT UNSIGNED DEFAULT NULL,
  status      VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/FIXING/CLOSED/RISK_ACCEPTED',
  close_evidence TEXT,
  close_date  DATE DEFAULT NULL,
  accepted_by BIGINT UNSIGNED DEFAULT NULL COMMENT '接受风险批准人',
  review_date DATE DEFAULT NULL COMMENT '复审日期（到期提醒）',
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_issue_no (factory_id, issue_no),
  KEY idx_issue_due (factory_id, status, review_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='未关闭问题';
