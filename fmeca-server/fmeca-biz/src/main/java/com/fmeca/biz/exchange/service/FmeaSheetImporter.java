package com.fmeca.biz.exchange.service;

import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.mapper.FmRecordMapper;
import com.fmeca.biz.analysis.fm.risk.RiskCalculator;
import com.fmeca.biz.analysis.fm.risk.RiskThresholdProvider;
import com.fmeca.biz.analysis.fm.service.FmRecordService;
import com.fmeca.biz.exchange.support.DictLabelResolver;
import com.fmeca.biz.exchange.support.ImportRefs;
import com.fmeca.biz.exchange.support.RowError;
import com.fmeca.biz.exchange.support.SheetCode;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 02 功能与FMEA 导入（M5-01，31 列见 01 §7.2.3）。
 *
 * AUTO 列（RPN/风险等级/是否需进一步RCM/行动优先级/复评RPN/风险降低率）读取但忽略，
 * 由服务端按判据版本与阈值重算；状态一律 DRAFT，方法纪律校验留给后续提交环节。
 */
@Service
public class FmeaSheetImporter extends AbstractSheetImporter<FmRecord> {

    public static final List<String> HEADERS = List.of(
            "FMEA编号", "设备编号", "部件编号", "功能", "性能标准", "功能失效", "失效模式",
            "失效原因/机理", "局部影响", "最终影响", "严重后果", "现有预防措施", "现有探测措施",
            "S", "O", "D", "RPN", "风险等级", "是否需进一步RCM", "行动优先级",
            "评分及数据依据", "O取证来源", "建议改进/维护措施", "目标降项", "预期目标分值",
            "责任部门", "计划完成日", "复评S", "复评O", "复评D", "措施验证日期",
            "处置结论/不安排理由", "关联RCM编号");

    private static final Pattern FM_NO = Pattern.compile("^FM-\\d{3}$");

    private final FmRecordService fmRecordService;
    private final FmRecordMapper fmRecordMapper;
    private final RiskThresholdProvider thresholdProvider;
    private final ImportRefs importRefs;
    private final DictLabelResolver dict;

    public FmeaSheetImporter(FmRecordService fmRecordService, FmRecordMapper fmRecordMapper,
                             RiskThresholdProvider thresholdProvider,
                             ImportRefs importRefs, DictLabelResolver dict) {
        this.fmRecordService = fmRecordService;
        this.fmRecordMapper = fmRecordMapper;
        this.thresholdProvider = thresholdProvider;
        this.importRefs = importRefs;
        this.dict = dict;
    }

    @Override
    protected SheetCode sheet() {
        return SheetCode.FMEA;
    }

    @Override
    protected List<String> headers() {
        return HEADERS;
    }

    @Override
    protected String bizNoColumn() {
        return "FMEA编号";
    }

    @Override
    protected Parsed<FmRecord> convert(Map<String, String> row, int rowNo,
                                       ImportRefs refs, DictLabelResolver d, List<RowError> errors) {
        String fmNo = text(row, "FMEA编号");
        if (!fmNo.isEmpty() && !FM_NO.matcher(fmNo).matches()) {
            errors.add(new RowError(rowNo, "FMEA编号", "编号格式应为 FM-三位数字：" + fmNo));
        }

        FmRecord fm = new FmRecord();
        fm.setFmNo(fmNo.isEmpty() ? null : fmNo);

        // 引用链：设备 + 部件（部件必须属于该设备）
        String eqNo = text(row, "设备编号");
        var eq = eqNo.isEmpty() ? null : refs.equipmentByNo().get(eqNo);
        if (eqNo.isEmpty()) {
            errors.add(new RowError(rowNo, "设备编号", "不能为空"));
        } else if (eq == null) {
            errors.add(new RowError(rowNo, "设备编号", "设备不存在：" + eqNo));
        } else {
            fm.setEquipmentId(eq.getId());
        }
        String cmpNo = text(row, "部件编号");
        var cmp = cmpNo.isEmpty() ? null : refs.componentByNo().get(cmpNo);
        if (cmpNo.isEmpty()) {
            errors.add(new RowError(rowNo, "部件编号", "不能为空"));
        } else if (cmp == null) {
            errors.add(new RowError(rowNo, "部件编号", "部件不存在：" + cmpNo));
        } else if (eq != null && !cmp.getEquipmentId().equals(eq.getId())) {
            errors.add(new RowError(rowNo, "部件编号", "部件 " + cmpNo + " 不属于设备 " + eqNo));
        } else {
            fm.setComponentId(cmp.getId());
        }

        // 九个必填文本列（requireBasics 同口径）
        fm.setFunctionDesc(require(row, rowNo, "功能", errors));
        fm.setPerfStd(require(row, rowNo, "性能标准", errors));
        fm.setFunctionFailure(require(row, rowNo, "功能失效", errors));
        fm.setFailureMode(require(row, rowNo, "失效模式", errors));
        fm.setFailureCause(require(row, rowNo, "失效原因/机理", errors));
        fm.setLocalEffect(require(row, rowNo, "局部影响", errors));
        fm.setFinalEffect(require(row, rowNo, "最终影响", errors));
        fm.setPrevention(require(row, rowNo, "现有预防措施", errors));
        fm.setDetection(require(row, rowNo, "现有探测措施", errors));

        fm.setSevereConsequence(ynVal(row, "严重后果", rowNo, errors));

        Integer s = intVal(row, "S", rowNo, errors, 1, 10);
        Integer o = intVal(row, "O", rowNo, errors, 1, 10);
        Integer dv = intVal(row, "D", rowNo, errors, 1, 10);
        if (text(row, "S").isEmpty()) {
            errors.add(new RowError(rowNo, "S", "不能为空"));
        }
        if (text(row, "O").isEmpty()) {
            errors.add(new RowError(rowNo, "O", "不能为空"));
        }
        if (text(row, "D").isEmpty()) {
            errors.add(new RowError(rowNo, "D", "不能为空"));
        }
        fm.setS(s);
        fm.setO(o);
        fm.setD(dv);

        // AUTO 列（RPN/风险等级/是否需进一步RCM/行动优先级）：忽略
        fm.setScoreBasis(require(row, rowNo, "评分及数据依据", errors));
        fm.setOEvidence(mapOEvidence(text(row, "O取证来源"), rowNo, errors));
        fm.setMeasure(require(row, rowNo, "建议改进/维护措施", errors));
        fm.setMeasureTarget(mapMeasureTarget(text(row, "目标降项"), rowNo, errors));
        fm.setTargetScore(intVal(row, "预期目标分值", rowNo, errors, 1, 10));

        // 责任部门：岗位名或数字 id
        fm.setDeptId(resolveDept(row, rowNo, refs, errors));
        fm.setPlanDate(requireDate(row, rowNo, "计划完成日", errors));

        fm.setRetestS(intVal(row, "复评S", rowNo, errors, 1, 10));
        fm.setRetestO(intVal(row, "复评O", rowNo, errors, 1, 10));
        fm.setRetestD(intVal(row, "复评D", rowNo, errors, 1, 10));
        fm.setMeasureVerifiedDate(dateVal(row, "措施验证日期", rowNo, errors));
        fm.setConclusion(require(row, rowNo, "处置结论/不安排理由", errors));
        // 关联RCM编号：下游生成，导入忽略
        // AUTO 列（复评RPN/风险降低率）：由服务端计算

        if (hasRowErrors(errors, rowNo)) {
            return null;
        }
        return new Parsed<>(fmNo.isEmpty() ? null : fmNo, fm);
    }

    @Override
    protected FmRecord findExisting(String bizNo, ImportRefs refs) {
        return refs.fmByNo().get(bizNo);
    }

    @Override
    protected void insert(FmRecord entity) {
        fmRecordService.createImported(entity, entity.getFmNo());
    }

    @Override
    protected void update(FmRecord existing, FmRecord entity) {
        existing.setFunctionDesc(entity.getFunctionDesc());
        existing.setPerfStd(entity.getPerfStd());
        existing.setFunctionFailure(entity.getFunctionFailure());
        existing.setFailureMode(entity.getFailureMode());
        existing.setFailureCause(entity.getFailureCause());
        existing.setLocalEffect(entity.getLocalEffect());
        existing.setFinalEffect(entity.getFinalEffect());
        existing.setSevereConsequence(entity.getSevereConsequence() == null ? "N" : entity.getSevereConsequence());
        existing.setPrevention(entity.getPrevention());
        existing.setDetection(entity.getDetection());
        existing.setS(entity.getS());
        existing.setO(entity.getO());
        existing.setD(entity.getD());
        existing.setScoreBasis(entity.getScoreBasis());
        existing.setOEvidence(entity.getOEvidence());
        existing.setMeasure(entity.getMeasure());
        existing.setMeasureTarget(entity.getMeasureTarget());
        existing.setTargetScore(entity.getTargetScore());
        existing.setDeptId(entity.getDeptId());
        existing.setPlanDate(entity.getPlanDate());
        existing.setRetestS(entity.getRetestS());
        existing.setRetestO(entity.getRetestO());
        existing.setRetestD(entity.getRetestD());
        existing.setMeasureVerifiedDate(entity.getMeasureVerifiedDate());
        existing.setConclusion(entity.getConclusion());
        // 判据版本以服务端启用版本为准；分数变化重算风险四项
        existing.setCriteriaVersion(entity.getCriteriaVersion());
        applyRisk(existing);
        fmRecordMapper.updateById(existing);
    }

    @Override
    protected ImportRefs refs() {
        return importRefs;
    }

    @Override
    protected DictLabelResolver dict() {
        return dict;
    }

    private void applyRisk(FmRecord fm) {
        var r = RiskCalculator.evaluate(fm.getS(), fm.getO(), fm.getD(),
                "Y".equals(fm.getSevereConsequence()), thresholdProvider.current());
        if (r == null) {
            fm.setRiskLevel(null);
            fm.setNeedRcm(null);
            fm.setActionPriority(null);
            fm.setHighSeverity(0);
            return;
        }
        fm.setRiskLevel(r.riskLevel());
        fm.setNeedRcm(r.needRcm());
        fm.setActionPriority(r.actionPriority());
        fm.setHighSeverity(r.highSeverity());
        // 降低率随分数重算（BR-6.1.5）
        if (fm.getRetestS() != null && fm.getRetestO() != null && fm.getRetestD() != null) {
            long rpn = (long) fm.getS() * fm.getO() * fm.getD();
            long re = (long) fm.getRetestS() * fm.getRetestO() * fm.getRetestD();
            if (rpn > 0) {
                fm.setReduceRate(java.math.BigDecimal.valueOf(rpn - re)
                        .divide(java.math.BigDecimal.valueOf(rpn), 4, java.math.RoundingMode.HALF_UP));
            }
        }
    }

    private String mapOEvidence(String v, int rowNo, List<RowError> errors) {
        if (v.isEmpty()) {
            return null;
        }
        return switch (v) {
            case "LEDGER", "本设备台账" -> "LEDGER";
            case "PEER", "同类设备统计" -> "PEER";
            case "VENDOR", "厂家寿命数据" -> "VENDOR";
            case "EXPERT", "专家估计" -> "EXPERT";
            default -> {
                errors.add(new RowError(rowNo, "O取证来源", "枚举值应为 本设备台账/同类设备统计/厂家寿命数据/专家估计：" + v));
                yield null;
            }
        };
    }

    private String mapMeasureTarget(String v, int rowNo, List<RowError> errors) {
        if (v.isEmpty()) {
            return null;
        }
        return switch (v) {
            case "S" -> "S";
            case "O" -> "O";
            case "D" -> "D";
            case "COMBO", "多项", "组合", "多项降分" -> "COMBO";
            default -> {
                errors.add(new RowError(rowNo, "目标降项", "枚举值应为 S/O/D/多项：" + v));
                yield null;
            }
        };
    }

    private Long resolveDept(Map<String, String> row, int rowNo, ImportRefs refs, List<RowError> errors) {
        String v = text(row, "责任部门");
        if (v.isEmpty()) {
            errors.add(new RowError(rowNo, "责任部门", "不能为空"));
            return null;
        }
        // 数字 id 直接采用；否则按岗位名匹配（现系统无独立部门表，责任部门落岗位）
        try {
            return Long.valueOf(v);
        } catch (NumberFormatException ignore) {
            // 继续按名称匹配
        }
        Long postId = refs.postIdsByName().get(v);
        if (postId == null) {
            errors.add(new RowError(rowNo, "责任部门", "按岗位名未找到：" + v));
        }
        return postId;
    }

    private String require(Map<String, String> row, int rowNo, String col, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            errors.add(new RowError(rowNo, col, "不能为空"));
        }
        return v;
    }

    private LocalDate requireDate(Map<String, String> row, int rowNo, String col, List<RowError> errors) {
        LocalDate d = dateVal(row, col, rowNo, errors);
        if (d == null && text(row, col).isEmpty()) {
            errors.add(new RowError(rowNo, col, "不能为空"));
        }
        return d;
    }

    private boolean hasRowErrors(List<RowError> errors, int rowNo) {
        return errors.stream().anyMatch(e -> e.row() == rowNo);
    }
}
