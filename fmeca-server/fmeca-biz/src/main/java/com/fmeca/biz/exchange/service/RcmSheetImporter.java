package com.fmeca.biz.exchange.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.mapper.RcmDecisionMapper;
import com.fmeca.biz.exchange.support.DictLabelResolver;
import com.fmeca.biz.exchange.support.ImportRefs;
import com.fmeca.biz.exchange.support.RowError;
import com.fmeca.biz.exchange.support.SheetCode;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 03 RCM决策导入（M5-02，30 列见 01 §7.2.4）。
 *
 * 快照列（功能/性能标准/功能失效/失效模式）不导入，由 FMEA 行派生（与 createFromFm 同口径）；
 * 状态列允许"已批准"，但评审人必须能按姓名匹配 sys_user，否则整行报错。
 */
@Service
public class RcmSheetImporter extends AbstractSheetImporter<RcmDecision> {

    public static final List<String> HEADERS = List.of(
            "RCM编号", "FMEA编号", "后果类别", "安全/环境后果", "隐蔽功能/保护功能", "可识别劣化征兆",
            "P-F间隔", "P-F间隔依据", "状态任务有效可行", "状态任务内容/测点",
            "定期恢复任务适用", "恢复任务及依据", "定期更换任务适用", "更换依据/寿命数据",
            "隐蔽功能测试要求", "无适用主动任务时的处置", "最终RCM策略", "策略选择依据",
            "初始周期/触发条件", "周期依据", "验证指标", "评审结论", "评审人", "评审日期", "状态");

    private static final Pattern RCM_NO = Pattern.compile("^RCM-\\d{3}$");

    private final RcmDecisionMapper rcmMapper;
    private final NoGenerator noGenerator;
    private final ImportRefs importRefs;
    private final DictLabelResolver dict;

    public RcmSheetImporter(RcmDecisionMapper rcmMapper, NoGenerator noGenerator,
                            ImportRefs importRefs, DictLabelResolver dict) {
        this.rcmMapper = rcmMapper;
        this.noGenerator = noGenerator;
        this.importRefs = importRefs;
        this.dict = dict;
    }

    @Override
    protected SheetCode sheet() {
        return SheetCode.RCM;
    }

    @Override
    protected List<String> headers() {
        return HEADERS;
    }

    @Override
    protected String bizNoColumn() {
        return "RCM编号";
    }

    @Override
    protected Parsed<RcmDecision> convert(Map<String, String> row, int rowNo,
                                          ImportRefs refs, DictLabelResolver d, List<RowError> errors) {
        String rcmNo = text(row, "RCM编号");
        if (!rcmNo.isEmpty() && !RCM_NO.matcher(rcmNo).matches()) {
            errors.add(new RowError(rowNo, "RCM编号", "编号格式应为 RCM-三位数字：" + rcmNo));
        }

        RcmDecision rcm = new RcmDecision();
        rcm.setRcmNo(rcmNo.isEmpty() ? null : rcmNo);

        // FMEA 引用 + 快照派生（与 createFromFm 同口径）
        String fmNo = text(row, "FMEA编号");
        FmRecord fm = fmNo.isEmpty() ? null : refs.fmByNo().get(fmNo);
        if (fmNo.isEmpty()) {
            errors.add(new RowError(rowNo, "FMEA编号", "不能为空"));
        } else if (fm == null) {
            errors.add(new RowError(rowNo, "FMEA编号", "FMEA 不存在：" + fmNo));
        } else {
            rcm.setFmId(fm.getId());
            rcm.setFmNo(fm.getFmNo());
            rcm.setEquipmentId(fm.getEquipmentId());
            rcm.setComponentId(fm.getComponentId());
            rcm.setFuncStdSnapshot(join(fm.getFunctionDesc(), fm.getPerfStd()));
            rcm.setFailureModeSnapshot(join(fm.getFailureMode(), fm.getFailureCause()));
            // uk_rcm_fm：一失效模式一 RCM（保留编号时排除本行自身）
            Long dup = rcmMapper.selectCount(new LambdaQueryWrapper<RcmDecision>()
                    .eq(RcmDecision::getFmId, fm.getId())
                    .ne(!rcmNo.isEmpty(), RcmDecision::getRcmNo, rcmNo));
            if (dup != null && dup > 0) {
                errors.add(new RowError(rowNo, "FMEA编号", "该 FMEA 已存在 RCM 决策（一失效模式一 RCM）：" + fmNo));
            }
        }

        rcm.setConsequenceType(mapEnum(row, rowNo, "后果类别", errors, Map.of(
                "HIDDEN", "隐蔽", "SAFETY", "安全", "ENV", "环境", "OPS", "运行",
                "QUALITY", "质量", "NON_OPS", "非运行", "COMBO", "组合")));
        rcm.setSafetyEnvConsequence(vfyVal(row, "安全/环境后果", rowNo, errors));
        rcm.setHiddenFunction(vfyVal(row, "隐蔽功能/保护功能", rowNo, errors));
        rcm.setDetectableSign(vfyVal(row, "可识别劣化征兆", rowNo, errors));
        rcm.setPfInterval(text(row, "P-F间隔"));
        rcm.setPfBasis(require(row, rowNo, "P-F间隔依据", errors));
        rcm.setStateTaskApplicable(vfyVal(row, "状态任务有效可行", rowNo, errors));
        rcm.setStateTaskDesc(text(row, "状态任务内容/测点"));
        rcm.setRestoreTaskApplicable(vfyVal(row, "定期恢复任务适用", rowNo, errors));
        rcm.setRestoreTaskDesc(text(row, "恢复任务及依据"));
        rcm.setReplaceTaskApplicable(vfyVal(row, "定期更换任务适用", rowNo, errors));
        rcm.setReplaceTaskDesc(text(row, "更换依据/寿命数据"));
        rcm.setHiddenTestReq(text(row, "隐蔽功能测试要求"));
        rcm.setNoTaskDisposal(text(row, "无适用主动任务时的处置"));
        rcm.setFinalStrategy(mapEnum(row, rowNo, "最终RCM策略", errors, Map.of(
                "STATE_MON", "状态监测", "PERIODIC_INSPECT", "定期检查", "PERIODIC_RESTORE", "定期恢复",
                "PERIODIC_REPLACE", "定期更换", "HIDDEN_TEST", "隐蔽功能测试", "RUN_TO_FAIL", "故障后维修",
                "DESIGN_CHANGE", "设计改进", "COMBO", "组合策略", "TO_REVIEW", "待评审")));
        rcm.setStrategyBasis(require(row, rowNo, "策略选择依据", errors));
        rcm.setInitCycle(require(row, rowNo, "初始周期/触发条件", errors));
        rcm.setCycleBasis(require(row, rowNo, "周期依据", errors));
        rcm.setVerifyMetric(require(row, rowNo, "验证指标", errors));

        // 评审信息 + 状态：已批准必须能匹配评审人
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
        String reviewerName = text(row, "评审人");
        if (!reviewerName.isEmpty()) {
            Long uid = refs.userIdsByNick().get(reviewerName);
            if (uid == null) {
                errors.add(new RowError(rowNo, "评审人", "按姓名未找到用户：" + reviewerName));
            } else {
                rcm.setReviewerId(uid);
            }
        }
        rcm.setReviewDate(dateVal(row, "评审日期", rowNo, errors));
        rcm.setReviewResult(text(row, "评审结论"));
        if ("APPROVED".equals(status) && (rcm.getReviewerId() == null || rcm.getReviewDate() == null)) {
            errors.add(new RowError(rowNo, "状态", "状态为已批准时必须填写可匹配的评审人与评审日期"));
        }
        rcm.setStatus(status == null ? "DRAFT" : status);
        rcm.setRev(0);
        rcm.setDeleted(0);

        if (hasRowErrors(errors, rowNo)) {
            return null;
        }
        return new Parsed<>(rcmNo.isEmpty() ? null : rcmNo, rcm);
    }

    @Override
    protected RcmDecision findExisting(String bizNo, ImportRefs refs) {
        return rcmMapper.selectOne(new LambdaQueryWrapper<RcmDecision>()
                .eq(RcmDecision::getRcmNo, bizNo));
    }

    @Override
    protected void insert(RcmDecision entity) {
        if (entity.getRcmNo() == null || entity.getRcmNo().isBlank()) {
            entity.setRcmNo(noGenerator.next(SeqKey.RCM, null));
        }
        rcmMapper.insert(entity);
    }

    @Override
    protected void update(RcmDecision existing, RcmDecision entity) {
        existing.setConsequenceType(entity.getConsequenceType());
        existing.setSafetyEnvConsequence(entity.getSafetyEnvConsequence());
        existing.setHiddenFunction(entity.getHiddenFunction());
        existing.setDetectableSign(entity.getDetectableSign());
        existing.setPfInterval(entity.getPfInterval());
        existing.setPfBasis(entity.getPfBasis());
        existing.setStateTaskApplicable(entity.getStateTaskApplicable());
        existing.setStateTaskDesc(entity.getStateTaskDesc());
        existing.setRestoreTaskApplicable(entity.getRestoreTaskApplicable());
        existing.setRestoreTaskDesc(entity.getRestoreTaskDesc());
        existing.setReplaceTaskApplicable(entity.getReplaceTaskApplicable());
        existing.setReplaceTaskDesc(entity.getReplaceTaskDesc());
        existing.setHiddenTestReq(entity.getHiddenTestReq());
        existing.setNoTaskDisposal(entity.getNoTaskDisposal());
        existing.setFinalStrategy(entity.getFinalStrategy());
        existing.setStrategyBasis(entity.getStrategyBasis());
        existing.setInitCycle(entity.getInitCycle());
        existing.setCycleBasis(entity.getCycleBasis());
        existing.setVerifyMetric(entity.getVerifyMetric());
        existing.setReviewResult(entity.getReviewResult());
        existing.setReviewerId(entity.getReviewerId());
        existing.setReviewDate(entity.getReviewDate());
        existing.setStatus(entity.getStatus());
        rcmMapper.updateById(existing);
    }

    @Override
    protected ImportRefs refs() {
        return importRefs;
    }

    @Override
    protected DictLabelResolver dict() {
        return dict;
    }

    /** 是/否/待验证 → Y/N/VFY（7 步适用性列口径，区别于 yn 三态） */
    private String vfyVal(Map<String, String> row, String col, int rowNo, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            return "TBC";
        }
        return switch (v) {
            case "是", "Y" -> "Y";
            case "否", "N" -> "N";
            case "待验证", "VFY", "待确认", "TBC" -> v.startsWith("待验") ? "VFY" : "TBC";
            default -> {
                errors.add(new RowError(rowNo, col, "枚举值应为 是/否/待验证：" + v));
                yield null;
            }
        };
    }

    /** 反查映射：码→中文；输入已是码则原样返回 */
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

    private static String join(String a, String b) {
        if (a == null && b == null) return "";
        if (a == null) return b;
        if (b == null) return a;
        return a + " / " + b;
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
