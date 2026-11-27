-- =====================================================================
-- R__tpl_seed.sql  模板库种子（M1-06）
-- 由 .tmp/gen_tpl_seed.py 从模板「12_完整示例」工作表逐格提取生成，未改写措辞；
-- 示例表未提供的列按示例语义补全，以「▲演示补全」标注，套用后必须人工复核。
-- 可重复执行：全部 upsert，按 uk_tpl / uk_tpl_fmea / uk_tpl_std / uk_tpl_sop 幂等。
-- =====================================================================

INSERT INTO tpl_package (factory_id, tpl_no, tpl_name, eq_category, eq_model, version,
                          status, source_type, source_doc, approved_by, approve_date,
                          item_fmea_cnt, item_std_cnt, rev, deleted, created_by, updated_by)
VALUES (0, 'TPL-JSJ-001', '减速机模板包（完整示例）', '减速机', NULL, '1.0',
        'PUBLISHED', 'SELF', 'FMEA-RCM设备维护标准一体化模板.xlsx · 12_完整示例', 1, '2026-11-27',
        2, 4, 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE tpl_name = VALUES(tpl_name), eq_category = VALUES(eq_category),
    status = VALUES(status), source_doc = VALUES(source_doc),
    item_fmea_cnt = VALUES(item_fmea_cnt), item_std_cnt = VALUES(item_std_cnt),
    deleted = 0;

SET @pkg := (SELECT id FROM tpl_package WHERE factory_id = 0 AND tpl_no = 'TPL-JSJ-001' AND version = '1.0' LIMIT 1);

-- 失效模式 1：润滑不良导致温升/卡滞  ▲演示补全：功能失效描述 / 局部影响 / 评分提示
INSERT INTO tpl_fmea (factory_id, package_id, seq_no, function_desc, perf_std, function_failure, failure_mode, failure_cause, local_effect, final_effect, severe_consequence, suggest_s, suggest_o, suggest_d, rec_strategy, score_hint, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 1, '在额定负载下连续传递扭矩，温升和振动受控', '演示：轴承座温度≤70℃，振动≤4.5 mm/s，无异常异音', '不能连续传递额定扭矩（温升或振动超限）', '润滑不良导致温升/卡滞', '补脂超量、油品错误或周期不当', '轴承温升、异常异音', '温升、异音、减速机停机', 'N', 8, 4, 4, '状态监测+润滑', '演示值：S 取「减速机停机」，O 取补脂/油品管理现状，D 取点检+巡检可发现；套用后须按判据库重新取证。', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE function_desc = VALUES(function_desc), perf_std = VALUES(perf_std), function_failure = VALUES(function_failure), failure_mode = VALUES(failure_mode), failure_cause = VALUES(failure_cause), local_effect = VALUES(local_effect), final_effect = VALUES(final_effect), severe_consequence = VALUES(severe_consequence), suggest_s = VALUES(suggest_s), suggest_o = VALUES(suggest_o), suggest_d = VALUES(suggest_d), rec_strategy = VALUES(rec_strategy), score_hint = VALUES(score_hint), deleted = 0;

-- 失效模式 2：联锁信号丢失或触头粘连  ▲演示补全：功能 / 性能标准 / 失效模式 / 局部影响 / 后果，未给分值故留空
INSERT INTO tpl_fmea (factory_id, package_id, seq_no, function_desc, perf_std, function_failure, failure_mode, failure_cause, local_effect, final_effect, severe_consequence, suggest_s, suggest_o, suggest_d, rec_strategy, score_hint, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 2, '安全门联锁：危险运动发生时切断动力', '危险运动时联锁可靠动作（禁止短接）', '安全门联锁不能停止危险运动', '联锁信号丢失或触头粘连', '外观检查无法证明功能', '联锁失效无外部征兆', '安全/隐蔽', 'Y', NULL, NULL, NULL, '隐蔽功能测试', '示例未给分值：套用后须按安全/隐蔽后果重新评分，禁止照搬。', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE function_desc = VALUES(function_desc), perf_std = VALUES(perf_std), function_failure = VALUES(function_failure), failure_mode = VALUES(failure_mode), failure_cause = VALUES(failure_cause), local_effect = VALUES(local_effect), final_effect = VALUES(final_effect), severe_consequence = VALUES(severe_consequence), suggest_s = VALUES(suggest_s), suggest_o = VALUES(suggest_o), suggest_d = VALUES(suggest_d), rec_strategy = VALUES(rec_strategy), score_hint = VALUES(score_hint), deleted = 0;

-- 标准项 1：INSPECT 异音、渗漏、温度  
INSERT INTO tpl_std (factory_id, package_id, seq_no, std_type, item_name, method, judge_text, cycle_hint, post_hint, disposal, record_req, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 1, 'INSPECT', '异音、渗漏、温度', '红外测温+目视', '≤70℃、无异常异音、无渗漏', '每班', NULL, '停机检查润滑与轴承，升级维修', NULL, 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE std_type = VALUES(std_type), item_name = VALUES(item_name), method = VALUES(method), judge_text = VALUES(judge_text), cycle_hint = VALUES(cycle_hint), post_hint = VALUES(post_hint), disposal = VALUES(disposal), record_req = VALUES(record_req), deleted = 0;

-- 标准项 2：PATROL 振动与温度趋势  
INSERT INTO tpl_std (factory_id, package_id, seq_no, std_type, item_name, method, judge_text, cycle_hint, post_hint, disposal, record_req, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 2, 'PATROL', '振动与温度趋势', '振动仪+趋势记录', '≤4.5 mm/s 且温升≤10℃', '每周', NULL, '复核测点，连续两次超预警则安排检修', NULL, 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE std_type = VALUES(std_type), item_name = VALUES(item_name), method = VALUES(method), judge_text = VALUES(judge_text), cycle_hint = VALUES(cycle_hint), post_hint = VALUES(post_hint), disposal = VALUES(disposal), record_req = VALUES(record_req), deleted = 0;

-- 标准项 3：LUBE 按量补脂  记录要求中的 {{设备编号}} / {{补脂人}} 为占位符示例
INSERT INTO tpl_std (factory_id, package_id, seq_no, std_type, item_name, method, judge_text, cycle_hint, post_hint, disposal, record_req, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 3, 'LUBE', '按量补脂', '黄油枪+电子秤', '指定脂品；补脂量按手册', '每2000h', NULL, '超量或错误油品立即隔离评估', '补脂量记录：{{设备编号}} / {{补脂人}}', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE std_type = VALUES(std_type), item_name = VALUES(item_name), method = VALUES(method), judge_text = VALUES(judge_text), cycle_hint = VALUES(cycle_hint), post_hint = VALUES(post_hint), disposal = VALUES(disposal), record_req = VALUES(record_req), deleted = 0;

-- 标准项 4：PM 减速器润滑系统检查与恢复  ▲演示补全：异常处置合并安全要求；record_req 含占位符示例
INSERT INTO tpl_std (factory_id, package_id, seq_no, std_type, item_name, method, judge_text, cycle_hint, post_hint, disposal, record_req, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 4, 'PM', '减速器润滑系统检查与恢复', '清洁、确认油品、按量补脂、复测温度振动', '温升/振动恢复且无渗漏', '每2000h或状态异常', '维修工', '超限则停机升级；安全要求：LOTO；确认无压、防误启动', '记录补脂量、温升、振动（{{设备编号}}）', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE std_type = VALUES(std_type), item_name = VALUES(item_name), method = VALUES(method), judge_text = VALUES(judge_text), cycle_hint = VALUES(cycle_hint), post_hint = VALUES(post_hint), disposal = VALUES(disposal), record_req = VALUES(record_req), deleted = 0;

-- SOP PM-001 第 1 步：停机、挂牌、上锁
INSERT INTO tpl_sop (factory_id, package_id, tpl_sop_no, step_no, activity, key_point, process_param, accept_std, safety_note, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 'PM-001', 1, '停机、挂牌、上锁', '按能量隔离规程执行', '按企业 LOTO 规程', '无残余能量', '禁止带压、带电作业', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE activity = VALUES(activity), key_point = VALUES(key_point), process_param = VALUES(process_param), accept_std = VALUES(accept_std), safety_note = VALUES(safety_note), deleted = 0;

-- SOP PM-001 第 2 步：外部清洁
INSERT INTO tpl_sop (factory_id, package_id, tpl_sop_no, step_no, activity, key_point, process_param, accept_std, safety_note, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 'PM-001', 2, '外部清洁', '清洁排脂孔周边', '无粉尘污染', '排脂通道畅通', '清洗剂远离密封件', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE activity = VALUES(activity), key_point = VALUES(key_point), process_param = VALUES(process_param), accept_std = VALUES(accept_std), safety_note = VALUES(safety_note), deleted = 0;

-- SOP PM-001 第 3 步：核对脂品牌号与批次
INSERT INTO tpl_sop (factory_id, package_id, tpl_sop_no, step_no, activity, key_point, process_param, accept_std, safety_note, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 'PM-001', 3, '核对脂品牌号与批次', '使用未过期指定润滑脂', '以厂家手册为准', '油品正确', '禁止混油', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE activity = VALUES(activity), key_point = VALUES(key_point), process_param = VALUES(process_param), accept_std = VALUES(accept_std), safety_note = VALUES(safety_note), deleted = 0;

-- SOP PM-001 第 4 步：定量补脂
INSERT INTO tpl_sop (factory_id, package_id, tpl_sop_no, step_no, activity, key_point, process_param, accept_std, safety_note, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 'PM-001', 4, '定量补脂', '缓慢注入，观察旧脂排出', '演示：20g/次；实际按手册', '演示±5%', '防止高压喷溅', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE activity = VALUES(activity), key_point = VALUES(key_point), process_param = VALUES(process_param), accept_std = VALUES(accept_std), safety_note = VALUES(safety_note), deleted = 0;

-- SOP PM-001 第 5 步：装回排脂口与防尘盖
INSERT INTO tpl_sop (factory_id, package_id, tpl_sop_no, step_no, activity, key_point, process_param, accept_std, safety_note, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 'PM-001', 5, '装回排脂口与防尘盖', '密封无夹边，按手册紧固', '按厂家扭矩', '无渗漏', '工具在校准有效期', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE activity = VALUES(activity), key_point = VALUES(key_point), process_param = VALUES(process_param), accept_std = VALUES(accept_std), safety_note = VALUES(safety_note), deleted = 0;

-- SOP PM-001 第 6 步：试运行
INSERT INTO tpl_sop (factory_id, package_id, tpl_sop_no, step_no, activity, key_point, process_param, accept_std, safety_note, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 'PM-001', 6, '试运行', '解除 LOTO 后按规程点动/低速运行', '演示：空载10min', '演示≤70℃/≤4.5mm/s', '人员远离旋转部位', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE activity = VALUES(activity), key_point = VALUES(key_point), process_param = VALUES(process_param), accept_std = VALUES(accept_std), safety_note = VALUES(safety_note), deleted = 0;

-- SOP PM-001 第 7 步：填写润滑记录和工单
INSERT INTO tpl_sop (factory_id, package_id, tpl_sop_no, step_no, activity, key_point, process_param, accept_std, safety_note, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 'PM-001', 7, '填写润滑记录和工单', '记录补脂量、温升、振动', '数据完整可追溯', '无漏项', '不涂改原始记录', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE activity = VALUES(activity), key_point = VALUES(key_point), process_param = VALUES(process_param), accept_std = VALUES(accept_std), safety_note = VALUES(safety_note), deleted = 0;

-- SOP PM-001 第 8 步：超限则停机升级
INSERT INTO tpl_sop (factory_id, package_id, tpl_sop_no, step_no, activity, key_point, process_param, accept_std, safety_note, rev, deleted, created_by, updated_by)
VALUES (0, @pkg, 'PM-001', 8, '超限则停机升级', '不反复补脂掩盖问题', '按异常处置流程', '方案批准后恢复', '禁止带故障运行', 0, 0, 1, 1)
ON DUPLICATE KEY UPDATE activity = VALUES(activity), key_point = VALUES(key_point), process_param = VALUES(process_param), accept_std = VALUES(accept_std), safety_note = VALUES(safety_note), deleted = 0;

