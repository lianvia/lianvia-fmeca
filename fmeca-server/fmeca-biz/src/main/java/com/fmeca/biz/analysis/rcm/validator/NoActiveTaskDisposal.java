package com.fmeca.biz.analysis.rcm.validator;

import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 无适用主动任务处置（FR-4.4）：
 * 状态任务 / 恢复任务 / 更换任务三项适用性均为 N 时，
 * T 列"无适用主动任务时的处置"(noTaskDisposal) 必填，
 * 且最终策略只能取 {RUN_TO_FAIL(故障后维修), DESIGN_CHANGE(设计改进), COMBO(组合策略)}。
 */
@Component
public class NoActiveTaskDisposal implements BizValidator<RcmDecision> {

    private static final Set<String> ALLOWED = Set.of("RUN_TO_FAIL", "DESIGN_CHANGE", "COMBO");

    @Override
    public String name() {
        return "NoActiveTaskDisposal";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(RcmDecision target, ValidatorContext ctx) {
        boolean stateN = "N".equalsIgnoreCase(nvl(target.getStateTaskApplicable()));
        boolean restoreN = "N".equalsIgnoreCase(nvl(target.getRestoreTaskApplicable()));
        boolean replaceN = "N".equalsIgnoreCase(nvl(target.getReplaceTaskApplicable()));
        if (!(stateN && restoreN && replaceN)) {
            return List.of();
        }
        List<Violation> vs = new ArrayList<>();
        if (nvl(target.getNoTaskDisposal()).isEmpty()) {
            vs.add(Violation.block(name(), "noTaskDisposal",
                    "状态/恢复/更换三项任务适用性均为“否”，必须填写 T 列“无适用主动任务时的处置”"));
        }
        String strategy = nvl(target.getFinalStrategy());
        if (!ALLOWED.contains(strategy)) {
            vs.add(Violation.block(name(), "finalStrategy",
                    "三项适用性均为“否”时，最终策略只能是故障后维修/设计改进/组合策略"
                            + "（RUN_TO_FAIL/DESIGN_CHANGE/COMBO），当前=" + strategy));
        }
        return vs;
    }

    private static String nvl(String s) {
        return s == null ? "" : s.trim();
    }
}
