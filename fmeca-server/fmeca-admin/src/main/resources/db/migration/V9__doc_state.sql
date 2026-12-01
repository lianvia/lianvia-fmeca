-- =====================================================================
-- V9__doc_state.sql  文档状态机（M2-08）
-- 为 fm_record 增加"待复核"标记与退回理由，支撑 APPROVED 后再修改的复核流程。
-- 状态流转由应用层 DocStateMachine 控制，这里只补充承载字段。
-- =====================================================================

ALTER TABLE fm_record
  ADD COLUMN review_required TINYINT UNSIGNED NOT NULL DEFAULT 0
      COMMENT '待复核：已批准记录再修改置1，审批通过清零（M3 影响分析用）'
      AFTER criteria_version,
  ADD COLUMN return_reason VARCHAR(500) DEFAULT NULL
      COMMENT '退回理由（PENDING→RETURNED 时填写）'
      AFTER review_required;
