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
 * 7 步向导完整性（FR-4.2）：按顺序逐项检查是否已决策，跳过任一步提交被拒并指明缺哪步。
 *
 * <p>转 RCM 骨架用 TBC（待确认）/ TO_REVIEW（待评审）作占位；向导每步保存时替换为真实取值。
 * 三态适用性中的 VFY（待验证）是合法终态，不算缺失，仅 TBC/空视为未决策。</p>
 */
@Component
public class RcmWizardComplete implements BizValidator<RcmDecision> {

    private static final Set<String> UNDECIDED = Set.of("", "TBC", "TO_REVIEW");

    @Override
    public String name() {
        return "RcmWizardComplete";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(RcmDecision target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        if (undecided(target.getConsequenceType())) {
            vs.add(Violation.block(name(), "consequenceType", "第1步【后果类别】未决策"));
        }
        if (undecided(target.getSafetyEnvConsequence())) {
            vs.add(Violation.block(name(), "safetyEnvConsequence", "第2步【安全/环境后果】未决策"));
        }
        if (undecided(target.getHiddenFunction())) {
            vs.add(Violation.block(name(), "hiddenFunction", "第3步【隐蔽功能】未决策"));
        }
        if (undecided(target.getDetectableSign())) {
            vs.add(Violation.block(name(), "detectableSign", "第4步【劣化征兆】未决策"));
        }
        if (textEmpty(target.getPfInterval()) || textEmpty(target.getPfBasis())) {
            vs.add(Violation.block(name(), "pfInterval", "第5步【P-F 间隔及依据】未填写"));
        }
        if (tbc(target.getStateTaskApplicable())
                || tbc(target.getRestoreTaskApplicable())
                || tbc(target.getReplaceTaskApplicable())) {
            vs.add(Violation.block(name(), "stateTaskApplicable", "第6步【任务适用性】尚有未决策项"));
        }
        if (undecided(target.getFinalStrategy())) {
            vs.add(Violation.block(name(), "finalStrategy", "第7步【最终策略】未决策"));
        }
        return vs;
    }

    private static boolean undecided(String s) {
        return UNDECIDED.contains(nvl(s).toUpperCase());
    }

    private static boolean tbc(String s) {
        return "".equals(nvl(s).toUpperCase()) || "TBC".equals(nvl(s).toUpperCase());
    }

    private static boolean textEmpty(String s) {
        return nvl(s).isEmpty();
    }

    private static String nvl(String s) {
        return s == null ? "" : s.trim();
    }
}
