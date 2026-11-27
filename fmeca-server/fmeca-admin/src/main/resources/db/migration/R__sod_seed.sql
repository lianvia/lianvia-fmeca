-- =====================================================================
-- R__sod_seed.sql  SOD 判据库基线（M1-05）
-- 文本原样取自模板「SOD评判标准」表，禁止改写措辞（企业准则依据）
-- 可重复执行：全部 upsert，按 uk_sod_item / uk_rule / uk_sod_ver 幂等
-- =====================================================================

INSERT INTO sod_version (factory_id, version, effective_date, change_note, is_active,
                         rev, deleted, created_by, updated_by)
VALUES (0, 'SOD-1.0', '2026-01-01', '模板「SOD评判标准」基线（30 条判据 + R1~R14）', 1, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE change_note = VALUES(change_note), deleted = 0, updated_by = 0;

SET @ver := (SELECT id FROM sod_version WHERE factory_id = 0 AND version = 'SOD-1.0' LIMIT 1);

-- 30 条判据：S/O/D 各 10 条，分值 1~10
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 10, '危险·无预警', '必须进入 RCM，禁止用低 O/D 抵消', '可能造成人员死亡或重大伤害、重大环境泄漏、违反强制法规，且失效前无可察觉征兆，或预警本身已失效', '防护罩与联锁同时失效后高速件飞出；有毒介质泄漏而人员无感知；急停按钮不可用', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 9, '危险·有预警', '必须进入 RCM，并验证预警链路有效', '后果同样涉及安全、环境或法规，但失效前有可察觉预警（报警、异响、可见泄漏），依赖人员及时正确响应', '轴承高温报警后仍可能抱死起火；润滑油渗漏至高温表面；安全门未联锁但有声光提示', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 8, '丧失主要功能', '必须进入 RCM，优先状态监测或定期恢复', '设备完全丧失主要功能，非计划停机超过 8 小时，或导致整线停产、批量产品报废', '主轴轴承抱死；减速机断齿；主电机绕组烧毁；液压泵失效致整机无法动作', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 7, '主要功能严重降级', '必须进入 RCM', '需降负荷运行，或造成 2～8 小时非计划停机，交付明显受影响，或合格率显著下降', '液压内泄致压力不足需降速生产；输送带频繁跑偏打滑；温控失准致产品降级', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 6, '功能中度降级', '进入 RCM 评估', '仍可运行但已超出工艺窗口，需在本班或本日内干预，停机约 0.5～2 小时', '机械密封渗漏需限期更换；减速机渗漏加快；振动达到报警值但尚未停机', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 5, '功能轻度降级', '纳入计划性维护', '性能偏离标准但仍在允许容忍范围内，可在下一次计划停机处理；能耗、备件消耗或维护工时上升', '过滤器压差升高；润滑脂补充周期缩短；皮带张力下降需重新张紧', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 4, '出现可见劣化征兆', '纳入点检/巡检趋势观察', '已出现可观察的劣化（渗油、松动、异响、锈蚀、温升），当前不影响功能与安全', '地脚螺栓松动；油封轻微渗油；联轴器弹性块磨损；护板锈蚀', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 3, '轻微影响', '一般不单独建任务', '仅影响外观、清洁、便利或舒适性，无功能、质量与安全后果', '护罩掉漆；非关键部位异响；照明灯管闪烁', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 2, '几乎无影响', '不建任务，须写明理由', '在严格标准下可判不合格，但对运行、质量、安全无实际影响', '铭牌字迹模糊；非关键指示缺失；装饰件松动', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'S', 1, '无影响', '不建任务', '后果可忽略，或该失效模式在可信运行环境下不会真实发生', '装饰件破损；已具备多重冗余且单点失效无任何后果', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 10, '极高', '定量参考：≥300（每天 1 次以上）', '同类工况下几乎每天发生，或设备正处于失效分布的早期高故障期', NULL, '故障台账月均 ≥25 次，或近 3 个月持续重复发生，须附工单号', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 9, '很高', '定量参考：50～300（每周多次）', '每周发生多次，历史数据与现场反馈一致', NULL, '近 12 个月故障或工单记录 ≥50 条，逐条可追溯', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 8, '高', '定量参考：20～50（约每周 1 次）', '大约每周发生一次，存在明显的周期规律', NULL, '台账 ≥20 条，或运行日志显示稳定的周周期', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 7, '较高', '定量参考：12～20（每 2～4 周 1 次）', '每月发生一次以上', NULL, '台账 12 条以上，或同类设备统计支持', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 6, '中高', '定量参考：6～12（每月约 1 次）', '每月一次左右', NULL, '台账 6～12 条，且统计口径明确为同一失效模式', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 5, '中', '定量参考：2～6（每季度约 1 次）', '每季度一次左右', NULL, '台账 2～6 条，或同类设备年度统计', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 4, '中低', '定量参考：1～2（每年 1～2 次）', '每年一至两次', NULL, '台账 1～2 条，并有厂家寿命数据支持', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 3, '低', '定量参考：0.3～1（1～3 年 1 次）', '数年仅发生一次', NULL, '本设备无记录时须引用同类设备数据，并注明工况、负载、环境的差异', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 2, '很低', '定量参考：＜0.3（3～10 年 1 次）', '处于寿命分布的远尾，正常维护下极少发生', NULL, '须有厂家寿命曲线、MTBF 或行业可靠性数据支持', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'O', 1, '极低／无记录', '定量参考：历史无记录（＞10 年一遇）', '设计裕度充分、工况远低于额定、同类产品无失效记录', NULL, '无历史不等于 1 分：新设备、新工况、改造后应取 5～7，并在 U 列注明待试运行回写', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 10, '不可探测', 'P-F 间隔：无劣化期或 P-F 间隔未知', '失效突发发生，只有在失效之后才能确认；隐蔽功能默认不低于 8 分', '无任何措施，靠失效后果暴露；备用泵启动失败、安全阀不动作', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 9, '事后发现', 'P-F 间隔：征兆已越过功能极限才暴露', '设备侧无征兆，由产品质量问题、停机事故或客户投诉事后发现', '产品超差检出后才发现精度丧失；电机烧毁后才发现润滑失效', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 8, '随机人工发现', 'P-F 间隔：发现时间不可控', '无计划、无判据，依赖个人经验偶然发现', '操作工偶然反馈；随机目视看到渗漏', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 7, '有观察无判据', 'P-F 间隔：有观察但覆盖不到该征兆', '巡检经过该部位，但没有检查项、没有限值、没有记录', '走过式巡检；目视看一眼但无判定标准', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 6, '计划性定性点检', 'P-F 间隔：覆盖征兆但判据主观', '有固定周期的看、听、摸、嗅检查，判据为正常或无异常', '班检听音辨异响；每日查泄漏；手感估温', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 5, '计划性定量检测，间隔偏长', 'P-F 间隔：检测间隔接近或大于 P-F 间隔', '有测量值与限值，但周期可能晚于可干预窗口', '季度振动检测；半年油液分析；年度精度检测', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 4, '计划性定量检测，间隔可控', 'P-F 间隔：检测间隔不超过 P-F 间隔的一半', '周期、限值、记录、责任人与执行率齐全并真正执行', '月度振动与测温；每周油位与压差记录；月度对中抽测', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 3, '趋势分析', 'P-F 间隔：可识别劣化趋势并预测失效窗口', '定期采样形成趋势曲线，设有预警值与升级规则', '油液光谱趋势分析；振动频谱与包络趋势；温度趋势报表', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 2, '在线监测报警', 'P-F 间隔：在 P-F 早期即可报警', '连续采集，设定预警值与停机值，并有明确的响应流程', '在线振动、温度、压力监测与报警；PHM 劣化模型', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;
INSERT INTO sod_criteria (version_id, kind, score, level_name, action_req, criteria, example, evidence_req, rev, deleted, created_by, updated_by) VALUES (@ver, 'D', 1, '在线联锁保护', 'P-F 间隔：在失效前自动处置', '实时监控并自动降速、卸载或联锁停机，且保护本身按周期做功能测试', '轴振动联锁停机；超温超压保护；安全回路定期功能测试', NULL, 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE level_name = VALUES(level_name), action_req = VALUES(action_req),
    criteria = VALUES(criteria), example = VALUES(example), evidence_req = VALUES(evidence_req),
    deleted = 0, updated_by = 0;

-- 14 条打分纪律 R1~R14
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R1', '只填整数', 'N/O/P 与 Y/Z/AA', 'S、O、D 一律填 1～10 的整数；已设数据校验，小数、区间、文字会被拒绝', '写“6~7”导致 RPN 不计算；分歧应讨制定值，而不是打小数', 'FORCE', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R2', 'S 只看后果', 'N', '严重度只依据 J（最终影响）与 K（安全/环境/法规），不考虑发生概率与探测能力', '因“很少发生”调低 S，安全类失效被排序掩盖', 'HINT', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R3', '取最严重的可信后果', 'N', '同一失效有多种后果时，按可信的最严重后果取分，并写明成立前提', '只按最常见后果打分，极端工况的后果无人负责', 'MANUAL', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R4', 'O 必须分级取证', 'O/U', '取证优先级：本设备台账 → 同类设备统计 → 厂家寿命/MTBF → 专家估计，逐级注明', '凭印象给分，后续周期与备件定额失去依据', 'FORCE', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R5', '新设备不取 1 分', 'O', '无历史记录时取偏保守值（通常 5～7），并在 U 列标注“待试运行回写”', '新设备给 O=1，试运行阶段即被证伪，而前三个月风险最高', 'FORCE', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R6', 'D 只评价现有手段', 'P/M', '只有“已执行、有判据、有记录”的手段计入；未落地的点检、在采购的传感器、规划中的 PHM 不计入', '把规划当现状，D 偏低、RPN 偏低，真实漏检风险被隐藏', 'FORCE', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R7', '隐蔽功能默认高分', 'P/K', '平时无法察觉、需要时才显现的功能（备用泵、联锁、安全阀、断电保护）D 不低于 8，必须安排功能测试', '只做外观检查，真正需要时不动作', 'FORCE', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R8', '不确定取保守', 'N/O/P', '证据冲突或缺失时取较高分，并在 U 列写清假设与待验证项', '全部分值扎堆在 5～7，RPN 失去排序能力', 'HINT', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R9', '安全后果不被平均', 'K/N/S', '涉及安全、环境、法规的失效，S≥9 且必须进 RCM，不因 RPN 低而豁免', '用低 O/D 把安全项压成“低风险”，属于方法性错误', 'FORCE', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R10', 'RPN 只用于排序', 'Q/R/T', 'RPN 决定处置先后，不得作为定周期的唯一依据；相同 RPN 可以对应不同策略', '按 RPN=150 一律安排季度点检，忽略 P-F 间隔与失效分布', 'HINT', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R11', '措施指向具体分值', 'V', '每条措施写明降低 S/O/D 中哪一项、如何做、预期降到几分', '措施与风险不对应，复评后分值不变，工作白做', 'FORCE', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R12', '落地后才复评', 'Y/Z/AA', '措施实施并验证有效后按同一判据重评；Q/R/S/T/AB/AC 为公式列，不得手工覆盖', '计划未执行就填复评分，风险降低率虚高', 'FORCE', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R13', '双人独立打分', 'N/O/P', '关键、重要设备由 2 人以上独立打分再对齐，差异 ≥3 分的逐项讨论并记录结论', '单人打分带入主观，评审会上争议不决', 'HINT', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;
INSERT INTO sod_rule (version_id, rule_no, topic, applies_to, requirement, common_error, enforcement, rev, deleted, created_by, updated_by) VALUES (@ver, 'R14', '依据留版本', 'U', '写明证据文件编号、版本与现场走查日期；标准修订、故障复盘、工况变化后重跑 FMEA', '依据文件废止后仍沿用旧分，复审无法追责', 'HINT', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE topic = VALUES(topic), applies_to = VALUES(applies_to),
    requirement = VALUES(requirement), common_error = VALUES(common_error),
    enforcement = VALUES(enforcement), deleted = 0, updated_by = 0;

