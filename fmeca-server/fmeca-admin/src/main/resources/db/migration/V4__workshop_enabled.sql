-- =====================================================================
-- V4__workshop_enabled.sql  产线启用状态（M0-06）
-- 取号要求：产线停用后其序列冻结，不可再生成新编号（docs/02 §1.6）
-- =====================================================================

ALTER TABLE md_workshop
    ADD COLUMN enabled TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '1启用 0停用' AFTER sort_no;
