package com.fmeca.biz.exchange.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.biz.analysis.rcm.mapper.RcmDecisionMapper;
import com.fmeca.biz.analysis.rcm.mapper.RcmStrategyMapper;
import com.fmeca.biz.exchange.support.DictLabelResolver;
import com.fmeca.biz.exchange.support.ImportRefs;
import com.fmeca.biz.exchange.support.RowError;
import com.fmeca.biz.exchange.support.SheetCode;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 04 策略与周期导入（M5-02，23 列见 01 §7.2.5 + M3-05 计量两列）。
 */
@Service
public class StrategySheetImporter extends AbstractSheetImporter<RcmStrategy> {

    public static final List<String> HEADERS = List.of(
            "策略编号", "RCM编号", "任务类型", "任务名称", "任务对象/测点", "适用且有效", "有效性依据",
            "周期单位", "初始周期", "周期依据", "P-F间隔", "预警窗口是否足够", "计量来源", "当前累计值",
            "试运行周期", "验证指标", "验证目标", "验证结果", "调整后周期",
            "责任岗位", "批准人", "批准日期", "状态", "备注");

    private static final Pattern ST_NO = Pattern.compile("^ST-\\d{3}$");

    private final RcmStrategyMapper strategyMapper;
    private final RcmDecisionMapper rcmMapper;
    private final NoGenerator noGenerator;
    private final ImportRefs importRefs;
    private final DictLabelResolver dict;

    public StrategySheetImporter(RcmStrategyMapper strategyMapper, RcmDecisionMapper rcmMapper,
                                 NoGenerator noGenerator, ImportRefs importRefs, DictLabelResolver dict) {
        this.strategyMapper = strategyMapper;
        this.rcmMapper = rcmMapper;
        this.noGenerator = noGenerator;
        this.importRefs = importRefs;
        this.dict = dict;
    }

    @Override
    protected SheetCode sheet() {
        return SheetCode.STRATEGY;
    }

    @Override
    protected List<String> headers() {
        return HEADERS;
    }

    @Override
    protected String bizNoColumn() {
        return "策略编号";
    }

    @Override
    protected Parsed<RcmStrategy> convert(Map<String, String> row, int rowNo,
                                          ImportRefs refs, DictLabelResolver d, List<RowError> errors) {
        String stNo = text(row, "策略编号");
        if (!stNo.isEmpty() && !ST_NO.matcher(stNo).matches()) {
            errors.add(new RowError(rowNo, "策略编号", "编号格式应为 ST-三位数字：" + stNo));
        }

        RcmStrategy st = new RcmStrategy();
        st.setStNo(stNo.isEmpty() ? null : stNo);

        // RCM 引用：编号必须存在，带出 fmNo / equipmentId
        String rcmNo = text(row, "RCM编号");
        RcmDecision rcm = rcmNo.isEmpty() ? null : findRcm(rcmNo);
        if (rcmNo.isEmpty()) {
            errors.add(new RowError(rowNo, "RCM编号", "不能为空"));
        } else if (rcm == null) {
            errors.add(new RowError(rowNo, "RCM编号", "RCM 决策不存在：" + rcmNo));
        } else {
            st.setRcmId(rcm.getId());
            st.setRcmNo(rcm.getRcmNo());
            st.setFmNo(rcm.getFmNo());
            st.setEquipmentId(rcm.getEquipmentId());
        }

        st.setTaskType(mapEnum(row, rowNo, "任务类型", errors, Map.of(
                "STATE_MON", "状态监测", "PERIODIC_INSPECT", "定期检查", "PERIODIC_RESTORE", "定期恢复",
                "PERIODIC_REPLACE", "定期更换", "FUNCTION_TEST", "功能测试", "LUBE", "润滑",
                "MODIFY", "改进", "RUN_TO_FAIL", "故障后维修")));
        st.setTaskName(require(row, rowNo, "任务名称", errors));
        st.setTargetPoint(require(row, rowNo, "任务对象/测点", errors));
        st.setApplicable(vfyVal(row, "适用且有效", rowNo, errors));
        st.setEffectiveBasis(require(row, rowNo, "有效性依据", errors));
        st.setCycleUnit(mapEnum(row, rowNo, "周期单位", errors, Map.of(
                "SHIFT", "班", "DAY", "天", "WEEK", "周", "MONTH", "月", "QUARTER", "季",
                "YEAR", "年", "RUN_HOUR", "运行小时", "CYCLE_COUNT", "循环次数",
                "EVENT", "事件触发", "STATE", "状态触发")));
        BigDecimal cycle = decVal(row, "初始周期", rowNo, errors);
        if (cycle != null && cycle.signum() <= 0) {
            errors.add(new RowError(rowNo, "初始周期", "必须大于 0"));
        }
        st.setCycleValue(cycle);
        st.setCycleBasis(require(row, rowNo, "周期依据", errors));
        st.setPfInterval(text(row, "P-F间隔"));
        st.setWarnWindowEnough(vfyVal(row, "预警窗口是否足够", rowNo, errors));
        st.setMeterSource(text(row, "计量来源"));
        st.setMeterValue(decVal(row, "当前累计值", rowNo, errors));
        st.setPilotCycle(decVal(row, "试运行周期", rowNo, errors));
        st.setVerifyMetric(require(row, rowNo, "验证指标", errors));
        st.setVerifyTarget(require(row, rowNo, "验证目标", errors));
        st.setVerifyResult(text(row, "验证结果"));
        st.setAdjustedCycle(decVal(row, "调整后周期", rowNo, errors));

        String postName = text(row, "责任岗位");
        if (!postName.isEmpty()) {
            Long postId = refs.postIdsByName().get(postName);
            if (postId == null) {
                errors.add(new RowError(rowNo, "责任岗位", "按岗位名未找到：" + postName));
            } else {
                st.setPostId(postId);
            }
        }

        String approverName = text(row, "批准人");
        if (!approverName.isEmpty()) {
            Long uid = refs.userIdsByNick().get(approverName);
            if (uid == null) {
                errors.add(new RowError(rowNo, "批准人", "按姓名未找到用户：" + approverName));
            } else {
                st.setApproverId(uid);
            }
        }
        st.setApproveDate(dateVal(row, "批准日期", rowNo, errors));

        String statusLabel = text(row, "状态");
        String status = d.codeOf("doc_state", statusLabel);
        if (status == null) {
            status = switch (statusLabel) {
                case "DRAFT", "PENDING", "APPROVED", "RETURNED", "DISABLED" -> statusLabel;
                case "" -> "DRAFT";
                default -> null;
            };
        }
        if (status == null) {
            errors.add(new RowError(rowNo, "状态", "枚举值应为 草稿/待评审/已批准/退回修改/已停用：" + statusLabel));
        }
        if ("APPROVED".equals(status) && (st.getApproverId() == null || st.getApproveDate() == null)) {
            errors.add(new RowError(rowNo, "状态", "状态为已批准时必须填写可匹配的批准人与批准日期"));
        }
        st.setStatus(status == null ? "DRAFT" : status);
        st.setRemark(text(row, "备注"));
        st.setRev(0);
        st.setDeleted(0);

        if (hasRowErrors(errors, rowNo)) {
            return null;
        }
        return new Parsed<>(stNo.isEmpty() ? null : stNo, st);
    }

    private RcmDecision findRcm(String rcmNo) {
        return rcmMapper.selectOne(new LambdaQueryWrapper<RcmDecision>()
                .eq(RcmDecision::getRcmNo, rcmNo));
    }

    @Override
    protected RcmStrategy findExisting(String bizNo, ImportRefs refs) {
        return strategyMapper.selectOne(new LambdaQueryWrapper<RcmStrategy>()
                .eq(RcmStrategy::getStNo, bizNo));
    }

    @Override
    protected void insert(RcmStrategy entity) {
        if (entity.getStNo() == null || entity.getStNo().isBlank()) {
            entity.setStNo(noGenerator.next(SeqKey.ST, null));
        }
        strategyMapper.insert(entity);
    }

    @Override
    protected void update(RcmStrategy existing, RcmStrategy entity) {
        existing.setRcmId(entity.getRcmId());
        existing.setRcmNo(entity.getRcmNo());
        existing.setFmNo(entity.getFmNo());
        existing.setEquipmentId(entity.getEquipmentId());
        existing.setTaskType(entity.getTaskType());
        existing.setTaskName(entity.getTaskName());
        existing.setTargetPoint(entity.getTargetPoint());
        existing.setApplicable(entity.getApplicable());
        existing.setEffectiveBasis(entity.getEffectiveBasis());
        existing.setCycleUnit(entity.getCycleUnit());
        existing.setCycleValue(entity.getCycleValue());
        existing.setMeterSource(entity.getMeterSource());
        existing.setMeterValue(entity.getMeterValue());
        existing.setCycleBasis(entity.getCycleBasis());
        existing.setPfInterval(entity.getPfInterval());
        existing.setWarnWindowEnough(entity.getWarnWindowEnough());
        existing.setPilotCycle(entity.getPilotCycle());
        existing.setVerifyMetric(entity.getVerifyMetric());
        existing.setVerifyTarget(entity.getVerifyTarget());
        existing.setVerifyResult(entity.getVerifyResult());
        existing.setAdjustedCycle(entity.getAdjustedCycle());
        existing.setPostId(entity.getPostId());
        existing.setApproverId(entity.getApproverId());
        existing.setApproveDate(entity.getApproveDate());
        existing.setStatus(entity.getStatus());
        existing.setRemark(entity.getRemark());
        strategyMapper.updateById(existing);
    }

    @Override
    protected ImportRefs refs() {
        return importRefs;
    }

    @Override
    protected DictLabelResolver dict() {
        return dict;
    }

    private String vfyVal(Map<String, String> row, String col, int rowNo, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            return "TBC";
        }
        return switch (v) {
            case "是", "Y" -> "Y";
            case "否", "N" -> "N";
            case "待验证", "VFY" -> "VFY";
            case "待确认", "TBC" -> "TBC";
            default -> {
                errors.add(new RowError(rowNo, col, "枚举值应为 是/否/待验证：" + v));
                yield null;
            }
        };
    }

    private String mapEnum(Map<String, String> row, int rowNo, String col,
                           List<RowError> errors, Map<String, String> codeToLabel) {
        String v = text(row, col);
        if (v.isEmpty()) {
            return null;
        }
        if (codeToLabel.containsKey(v)) {
            return v;
        }
        for (Map.Entry<String, String> e : codeToLabel.entrySet()) {
            if (e.getValue().equals(v)) {
                return e.getKey();
            }
        }
        errors.add(new RowError(rowNo, col, "枚举值不在可选范围：" + v));
        return null;
    }

    private String require(Map<String, String> row, int rowNo, String col, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            errors.add(new RowError(rowNo, col, "不能为空"));
        }
        return v;
    }

    private LocalDate parseDate(Map<String, String> row, String col, int rowNo, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            return null;
        }
        String s = v.length() > 10 ? v.substring(0, 10) : v;
        for (String p : new String[]{"yyyy-MM-dd", "yyyy/M/d", "yyyy-M-d", "yyyy.MM.dd"}) {
            try {
                return LocalDate.parse(s, java.time.format.DateTimeFormatter.ofPattern(p));
            } catch (Exception ignore) {
                // 尝试下一种格式
            }
        }
        errors.add(new RowError(rowNo, col, "日期格式应为 yyyy-MM-dd：" + v));
        return null;
    }

    private boolean hasRowErrors(List<RowError> errors, int rowNo) {
        return errors.stream().anyMatch(e -> e.row() == rowNo);
    }
}
