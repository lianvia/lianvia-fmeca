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
 * 隐蔽功能测试要求（FR-4.5）：
 * hiddenFunction='Y' 时，S 列"隐蔽功能测试要求"必填，且最终策略须为 HIDDEN_TEST
 * 或在策略依据中说明不走隐蔽功能测试的理由（"含隐蔽功能测试或说明理由"）。
 */
@Component
public class HiddenTestRequired implements BizValidator<RcmDecision> {

    private static final Set<String> HIDDEN_STRATEGY = Set.of("HIDDEN_TEST", "COMBO");

    @Override
    public String name() {
        return "HiddenTestRequired";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(RcmDecision target, ValidatorContext ctx) {
        if (!"Y".equalsIgnoreCase(nvl(target.getHiddenFunction()))) {
            return List.of();
        }
        List<Violation> vs = new ArrayList<>();
        if (nvl(target.getHiddenTestReq()).isEmpty()) {
            vs.add(Violation.block(name(), "hiddenTestReq",
                    "隐蔽功能=是，必须填写 S 列“隐蔽功能测试要求”"));
        }
        String strategy = nvl(target.getFinalStrategy());
        String basis = nvl(target.getStrategyBasis());
        if (!HIDDEN_STRATEGY.contains(strategy) && !basis.contains("隐蔽")) {
            vs.add(Violation.block(name(), "finalStrategy",
                    "隐蔽功能=是，最终策略应含“隐蔽功能测试”(HIDDEN_TEST/COMBO)，"
                            + "或在策略依据中说明不走隐蔽功能测试的理由"));
        }
        return vs;
    }

    private static String nvl(String s) {
        return s == null ? "" : s.trim();
    }
}
