-- =====================================================================
-- R__dict_seed.sql  字典种子（可重复执行，幂等）
-- 18 组短码字典（来自 Excel 99_下拉字典 列 1~18）
-- 短码 = 英文大写缩写；中文 = 展示标签；前端/导入只认短码
-- =====================================================================

-- 工具：先清空全局字典（sys_dict_data 属 sys_* 全局表），再按定义逐条插入
-- dict_code 是 BIGINT 主键但非自增，用用户变量递增
DELETE FROM sys_dict_data WHERE dict_type IN (
    'yn', 'criticality', 'consequence', 'rcm_strategy', 'doc_state', 'std_type',
    'lube_attr', 'lube_method', 'lube_unit', 'pm_task_type', 'trial_record_type',
    'review_result', 'check_result', 'issue_state', 'cycle_unit',
    'applicability', 'pm_level', 'release_conclusion'
);

SET @dict_row = 0;

-- 1) yn 是否（三态 Y/N/TBC，业务额外 VFY/NA 用作字典扩展位）
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'yn', '是',     'Y',   1, '0'),
(@dict_row := @dict_row + 1, 'yn', '否',     'N',   2, '0'),
(@dict_row := @dict_row + 1, 'yn', '待确认', 'TBC', 3, '0');

-- 2) criticality 关键性
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'criticality', '高', 'H', 1, '0'),
(@dict_row := @dict_row + 1, 'criticality', '中', 'M', 2, '0'),
(@dict_row := @dict_row + 1, 'criticality', '低', 'L', 3, '0');

-- 3) consequence 后果类别
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'consequence', '隐蔽',   'HID',  1, '0'),
(@dict_row := @dict_row + 1, 'consequence', '安全',   'SAF',  2, '0'),
(@dict_row := @dict_row + 1, 'consequence', '环境',  'ENV',  3, '0'),
(@dict_row := @dict_row + 1, 'consequence', '运行',  'OPR',  4, '0'),
(@dict_row := @dict_row + 1, 'consequence', '质量',   'QLT',  5, '0'),
(@dict_row := @dict_row + 1, 'consequence', '非运行','NOPR', 6, '0'),
(@dict_row := @dict_row + 1, 'consequence', '组合',  'MIX',  7, '0');

-- 4) rcm_strategy RCM 策略
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'rcm_strategy', '状态监测',     'CBM',   1, '0'),
(@dict_row := @dict_row + 1, 'rcm_strategy', '定期检查',     'INS',   2, '0'),
(@dict_row := @dict_row + 1, 'rcm_strategy', '定期恢复',     'RSN',   3, '0'),
(@dict_row := @dict_row + 1, 'rcm_strategy', '定期更换',     'RPL',   4, '0'),
(@dict_row := @dict_row + 1, 'rcm_strategy', '隐蔽功能测试','HIDTST',5, '0'),
(@dict_row := @dict_row + 1, 'rcm_strategy', '故障后维修',   'RUNF',  6, '0'),
(@dict_row := @dict_row + 1, 'rcm_strategy', '设计改进',     'RED',   7, '0'),
(@dict_row := @dict_row + 1, 'rcm_strategy', '组合策略',     'MIX',   8, '0'),
(@dict_row := @dict_row + 1, 'rcm_strategy', '待评审',       'TBC',   9, '0');

-- 5) doc_state 通用状态
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'doc_state', '草稿',     'DRAFT',   1, '0'),
(@dict_row := @dict_row + 1, 'doc_state', '待评审',   'REVIEW',  2, '0'),
(@dict_row := @dict_row + 1, 'doc_state', '已批准',   'APPROVED',3, '0'),
(@dict_row := @dict_row + 1, 'doc_state', '退回修改','REWORK',  4, '0'),
(@dict_row := @dict_row + 1, 'doc_state', '已停用',   'OBSOLETE',5, '0');

-- 6) std_type 标准类型
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'std_type', '定量', 'QTY',    1, '0'),
(@dict_row := @dict_row + 1, 'std_type', '定性', 'QLT',    2, '0'),
(@dict_row := @dict_row + 1, 'std_type', '功能', 'FUNC',   3, '0'),
(@dict_row := @dict_row + 1, 'std_type', '状态', 'STATE',  4, '0'),
(@dict_row := @dict_row + 1, 'std_type', '其他', 'OTH',    5, '0');

-- 7) lube_attr 润滑属性
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'lube_attr', '需润滑', 'NEED',   1, '0'),
(@dict_row := @dict_row + 1, 'lube_attr', '禁油',   'NO_OIL', 2, '0'),
(@dict_row := @dict_row + 1, 'lube_attr', '免润滑','SELF',   3, '0'),
(@dict_row := @dict_row + 1, 'lube_attr', '待确认', 'TBC',    4, '0');

-- 8) lube_method 润滑方式
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'lube_method', '脂润滑',     'GREASE',   1, '0'),
(@dict_row := @dict_row + 1, 'lube_method', '油润滑',     'OIL',      2, '0'),
(@dict_row := @dict_row + 1, 'lube_method', '油浴',       'OIL_BATH', 3, '0'),
(@dict_row := @dict_row + 1, 'lube_method', '飞溅',       'SPLASH',   4, '0'),
(@dict_row := @dict_row + 1, 'lube_method', '集中润滑',   'CENTRAL',  5, '0'),
(@dict_row := @dict_row + 1, 'lube_method', '其他',       'OTH',      6, '0');

-- 9) lube_unit 单位
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'lube_unit', 'g',    'G',    1, '0'),
(@dict_row := @dict_row + 1, 'lube_unit', 'mL',   'ML',   2, '0'),
(@dict_row := @dict_row + 1, 'lube_unit', 'L',    'L',    3, '0'),
(@dict_row := @dict_row + 1, 'lube_unit', '滴',   'DROP', 4, '0'),
(@dict_row := @dict_row + 1, 'lube_unit', '油位', 'LEVEL',5, '0'),
(@dict_row := @dict_row + 1, 'lube_unit', '按需', 'ASNEEDED', 6, '0'),
(@dict_row := @dict_row + 1, 'lube_unit', '其他', 'OTH',  7, '0');

-- 10) pm_task_type 任务类型
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'pm_task_type', '状态监测',   'CBM',    1, '0'),
(@dict_row := @dict_row + 1, 'pm_task_type', '定期检查',   'INS',    2, '0'),
(@dict_row := @dict_row + 1, 'pm_task_type', '定期恢复',   'RSN',    3, '0'),
(@dict_row := @dict_row + 1, 'pm_task_type', '定期更换',   'RPL',    4, '0'),
(@dict_row := @dict_row + 1, 'pm_task_type', '功能测试',   'FUNCTST',5, '0'),
(@dict_row := @dict_row + 1, 'pm_task_type', '润滑',       'LUBE',   6, '0'),
(@dict_row := @dict_row + 1, 'pm_task_type', '改造',       'MOD',    7, '0'),
(@dict_row := @dict_row + 1, 'pm_task_type', '故障后维修', 'RUNF',   8, '0');

-- 11) trial_record_type 记录类型
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'trial_record_type', '试运行',     'TRIAL',   1, '0'),
(@dict_row := @dict_row + 1, 'trial_record_type', '故障',       'FAULT',   2, '0'),
(@dict_row := @dict_row + 1, 'trial_record_type', '状态趋势',   'TREND',   3, '0'),
(@dict_row := @dict_row + 1, 'trial_record_type', '误报',       'FP',      4, '0'),
(@dict_row := @dict_row + 1, 'trial_record_type', '漏报',       'FN',      5, '0'),
(@dict_row := @dict_row + 1, 'trial_record_type', '维护工时',   'LABOR',   6, '0'),
(@dict_row := @dict_row + 1, 'trial_record_type', '周期复审',   'REVIEW',  7, '0');

-- 12) review_result 审批结果
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'review_result', '待审核',     'TBD',     1, '0'),
(@dict_row := @dict_row + 1, 'review_result', '通过',       'PASS',    2, '0'),
(@dict_row := @dict_row + 1, 'review_result', '有条件通过','COND',    3, '0'),
(@dict_row := @dict_row + 1, 'review_result', '退回修改',   'REWORK',  4, '0'),
(@dict_row := @dict_row + 1, 'review_result', '不适用',     'NA',      5, '0');

-- 13) check_result 检查结果
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'check_result', '待检查', 'TBD',    1, '0'),
(@dict_row := @dict_row + 1, 'check_result', '不通过', 'FAIL',   2, '0'),
(@dict_row := @dict_row + 1, 'check_result', '通过',   'PASS',   3, '0'),
(@dict_row := @dict_row + 1, 'check_result', '不适用', 'NA',     4, '0');

-- 14) issue_state 问题状态
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'issue_state', '未关闭',  'OPEN',     1, '0'),
(@dict_row := @dict_row + 1, 'issue_state', '整改中',  'FIXING',   2, '0'),
(@dict_row := @dict_row + 1, 'issue_state', '已关闭', 'CLOSED',   3, '0'),
(@dict_row := @dict_row + 1, 'issue_state', '接受风险','RISK_ACC', 4, '0');

-- 15) cycle_unit 周期单位
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'cycle_unit', '班',         'SHIFT',  1, '0'),
(@dict_row := @dict_row + 1, 'cycle_unit', '天',         'DAY',    2, '0'),
(@dict_row := @dict_row + 1, 'cycle_unit', '周',         'WEEK',   3, '0'),
(@dict_row := @dict_row + 1, 'cycle_unit', '月',         'MONTH',  4, '0'),
(@dict_row := @dict_row + 1, 'cycle_unit', '季',         'QUARTER',5, '0'),
(@dict_row := @dict_row + 1, 'cycle_unit', '年',         'YEAR',   6, '0'),
(@dict_row := @dict_row + 1, 'cycle_unit', '运行小时',   'HRS',    7, '0'),
(@dict_row := @dict_row + 1, 'cycle_unit', '循环次数',   'CYCLE',  8, '0'),
(@dict_row := @dict_row + 1, 'cycle_unit', '事件触发',   'EVENT',  9, '0'),
(@dict_row := @dict_row + 1, 'cycle_unit', '状态触发',   'STATE',  10, '0');

-- 16) applicability 适用性（三态 Y/N/VFY）
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'applicability', '是',       'Y',    1, '0'),
(@dict_row := @dict_row + 1, 'applicability', '否',       'N',    2, '0'),
(@dict_row := @dict_row + 1, 'applicability', '待验证',   'VFY',  3, '0');

-- 17) pm_level 维护等级
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'pm_level', '日常',   'DAILY',   1, '0'),
(@dict_row := @dict_row + 1, 'pm_level', '周保',   'WEEKLY',  2, '0'),
(@dict_row := @dict_row + 1, 'pm_level', '月保',   'MONTHLY', 3, '0'),
(@dict_row := @dict_row + 1, 'pm_level', '季保',   'QUARTERLY',4, '0'),
(@dict_row := @dict_row + 1, 'pm_level', '年保',   'YEARLY',  5, '0'),
(@dict_row := @dict_row + 1, 'pm_level', '大修',   'OVERHAUL',6, '0'),
(@dict_row := @dict_row + 1, 'pm_level', '状态触发','STATE',   7, '0'),
(@dict_row := @dict_row + 1, 'pm_level', '故障后', 'RUNF',    8, '0');

-- 18) release_conclusion 发布结论
INSERT INTO sys_dict_data(dict_code, dict_type, dict_label, dict_value, sort, status) VALUES
(@dict_row := @dict_row + 1, 'release_conclusion', '待审批',   'TBD',     1, '0'),
(@dict_row := @dict_row + 1, 'release_conclusion', '批准发布','RELEASE', 2, '0'),
(@dict_row := @dict_row + 1, 'release_conclusion', '退回修改','REWORK',  3, '0'),
(@dict_row := @dict_row + 1, 'release_conclusion', '作废',     'OBSOLETE',4, '0');
