-- =====================================================================
-- R__param_seed.sql  业务参数种子（可重复执行，幂等）
-- 全局默认（factory_id=0）。工厂级覆盖由 sys_param 同 key 不同 factory_id 提供。
-- =====================================================================

INSERT INTO sys_param
    (factory_id, param_key, param_value, version, effective_date, remark, created_by, updated_by)
VALUES
    (0, 'rpn.extreme',        CAST('200' AS JSON), '1.0', '2026-01-01', 'RPN 极高风险阈值（>= 即 EXTREME）', 0, 0),
    (0, 'rpn.high',           CAST('100' AS JSON), '1.0', '2026-01-01', 'RPN 高风险阈值', 0, 0),
    (0, 'rpn.medium',         CAST('50'  AS JSON), '1.0', '2026-01-01', 'RPN 中风险阈值（>= 即触发 RCM）', 0, 0),
    (0, 'new_equipment.months', CAST('12' AS JSON), '1.0', '2026-01-01', '新设备保护期（月），期内不可评 O=1', 0, 0),
    (0, 'dual_score.gap',     CAST('3'   AS JSON), '1.0', '2026-01-01', '双人评分最大允许差值', 0, 0)
ON DUPLICATE KEY UPDATE
    param_value    = VALUES(param_value),
    remark         = VALUES(remark),
    updated_by     = VALUES(updated_by),
    updated_at     = CURRENT_TIMESTAMP;
