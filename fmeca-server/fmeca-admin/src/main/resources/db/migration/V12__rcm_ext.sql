-- =====================================================================
-- V12 · RCM 扩展（M3-05 策略计量 + M3-06 内置 RCM 决策）
-- 说明：原规划 V12 留给 M4 standards（见 02 §9.1），因 M3-05/M3-06 需要
--       持久化列而提前占用；M4 起顺延为 V13~V16（02 §9.1 已同步修订）。
-- =====================================================================

-- 1. 策略计量列（FR-5.2）：周期单位为 RUN_HOUR/CYCLE_COUNT/EVENT/STATE 时必填
ALTER TABLE rcm_strategy
  ADD COLUMN meter_source VARCHAR(100) DEFAULT NULL COMMENT '计量来源（运行小时/循环次数/事件/状态触发必填）' AFTER cycle_value,
  ADD COLUMN meter_value DECIMAL(14,2) DEFAULT NULL COMMENT '当前累计值' AFTER meter_source;

-- 2. 内置元件 RCM 决策（M3-06 方案 A）：存 7 步决策的结构化默认答案（JSON）
ALTER TABLE tpl_fmea
  ADD COLUMN rcm_decision_json TEXT NULL COMMENT '内置RCM决策JSON（7步结构化默认答案）' AFTER score_hint;
