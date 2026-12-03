-- =====================================================================
-- V16__route.sql  M6-02 巡检路线（FR-6.9~6.11）
-- 内容：pt_route（路线，每版本一行独立受控）/ pt_route_item（顺序 + 引用标准）
-- 设计来源：docs/02 §4.6.1（照抄不改列）
-- 说明：路线不走发布批次，approve 通道独立生成 std_snapshot(doc_type='ROUTE')；
--       顺序号唯一且连续由 Service 保证；标准与路线多对多。
-- 铁律：已执行脚本只读，不可再修改
-- =====================================================================

-- 33. 巡检路线（受控文档，doc_type = ROUTE）
CREATE TABLE IF NOT EXISTS pt_route (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id   BIGINT UNSIGNED NOT NULL,
  doc_no       VARCHAR(32) NOT NULL COMMENT 'RT-001',
  version      VARCHAR(16) NOT NULL DEFAULT '1.0',
  route_name   VARCHAR(200) NOT NULL,
  area         VARCHAR(100) DEFAULT NULL COMMENT '区域/装置',
  shift_code   VARCHAR(32)  DEFAULT NULL COMMENT '班次',
  post_id      BIGINT UNSIGNED NOT NULL COMMENT '责任岗位',
  est_minutes  INT UNSIGNED DEFAULT NULL COMMENT '预计工时(分钟)',
  scope_desc   VARCHAR(300) DEFAULT NULL COMMENT '覆盖设备范围说明',
  item_count   INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '检查点数量（冗余）',
  status       VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PENDING/PUBLISHED/RETURNED/OBSOLETE',
  is_current   TINYINT UNSIGNED NOT NULL DEFAULT 1,
  effective_date DATE DEFAULT NULL,
  approver_id  BIGINT UNSIGNED DEFAULT NULL,
  approve_date DATE DEFAULT NULL,
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_route_ver (factory_id, doc_no, version),
  KEY idx_route_eq (factory_id, is_current, status),
  CONSTRAINT ck_route_status CHECK (status IN ('DRAFT','PENDING','PUBLISHED','RETURNED','OBSOLETE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='巡检路线';

-- 34. 路线项（顺序 + 引用标准）
CREATE TABLE IF NOT EXISTS pt_route_item (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id  BIGINT UNSIGNED NOT NULL,
  route_id    BIGINT UNSIGNED NOT NULL,
  route_doc_no VARCHAR(32) NOT NULL,
  route_version VARCHAR(16) NOT NULL,
  seq_no      INT NOT NULL COMMENT '路线内顺序，唯一且连续',
  std_doc_no  VARCHAR(32) NOT NULL COMMENT '引用 SP-xxx 或 PT-xxx',
  std_type    VARCHAR(16) NOT NULL COMMENT 'INSPECT/PATROL',
  equipment_id BIGINT UNSIGNED NOT NULL COMMENT '冗余，便于按设备反查路线',
  dwell_note  VARCHAR(200) DEFAULT NULL COMMENT '停留/记录/拍照要求',
  rev INT UNSIGNED NOT NULL DEFAULT 0,
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by BIGINT UNSIGNED NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by BIGINT UNSIGNED NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_route_seq (route_id, seq_no),
  KEY idx_ri_std (factory_id, std_doc_no) COMMENT '查某条标准被哪些路线引用',
  KEY idx_ri_eq (factory_id, equipment_id),
  CONSTRAINT ck_ri_type CHECK (std_type IN ('INSPECT','PATROL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='巡检路线项';
