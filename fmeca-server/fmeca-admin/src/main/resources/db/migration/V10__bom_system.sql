-- =====================================================================
-- V10__bom_system.sql  设备 BOM 系统层（评审 v3.0 UI 设计 · B1/B2）
--
-- 设计依据：docs/05-前端UI设计.md v3.0
--   设备 → 系统（BOM 拆解层）→ 部件；添加系统时按内置模板自动关联元件，
--   并从元件库（tpl_package/tpl_fmea，tpl_no 前缀 TPL-CMP-）复制默认 FMEA。
-- 同时为 tpl_fmea 补三列：现有预防/探测措施与 O 取证来源——
-- 元件库套用生成 fm_record 时，save 校验器（FM_FIELD_REQUIRED /
-- OEvidenceRequired / DetectionWithoutMeasure）需要这些字段非空。
-- =====================================================================

-- 1. 系统层：设备下的功能子系统（传动/控制/检测…），tpl_key 非空表示由内置模板创建
CREATE TABLE IF NOT EXISTS md_system (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  factory_id   BIGINT UNSIGNED NOT NULL COMMENT '租户拦截器自动注入',
  equipment_id BIGINT UNSIGNED NOT NULL,
  sys_name     VARCHAR(100) NOT NULL COMMENT '如：传动系统',
  tpl_key      VARCHAR(32) DEFAULT NULL COMMENT '内置系统模板键（drive/ctrl/detect/air），NULL=自定义',
  sort_no      INT NOT NULL DEFAULT 0,
  rev          INT UNSIGNED NOT NULL DEFAULT 0,
  deleted      TINYINT UNSIGNED NOT NULL DEFAULT 0,
  created_by   BIGINT UNSIGNED NOT NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_by   BIGINT UNSIGNED NOT NULL,
  updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_mdsys_eq (factory_id, equipment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备系统层（BOM 拆解）';

-- 2. 部件挂到系统（可空：历史数据 / 未拆系统的部件）
ALTER TABLE md_component
  ADD COLUMN system_id BIGINT UNSIGNED DEFAULT NULL COMMENT '所属系统（md_system.id），NULL=未挂系统' AFTER equipment_id,
  ADD KEY idx_cmp_sys (system_id);

-- 3. 元件库套用所需的模板字段（对既有模板包为 NULL，不影响的种子语义）
ALTER TABLE tpl_fmea
  ADD COLUMN prevention VARCHAR(300) DEFAULT NULL COMMENT '现有预防措施（元件库种子必填）' AFTER severe_consequence,
  ADD COLUMN detection  VARCHAR(300) DEFAULT NULL COMMENT '现有探测措施（元件库种子必填，不得为"无"当 D<9）' AFTER prevention,
  ADD COLUMN o_evidence VARCHAR(16) DEFAULT NULL COMMENT 'O 取证来源 LEDGER/PEER/VENDOR/EXPERT' AFTER detection;
