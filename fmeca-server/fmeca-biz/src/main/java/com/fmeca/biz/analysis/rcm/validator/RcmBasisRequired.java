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
 * RCM 依据必填且不得"仅凭 RPN/经验"（FR-5.3 / BR-6.3.1，U8）：
 * - P-F 依据、周期依据、策略依据在提交时必须填写；
 * - 依据须来自厂家要求 / 寿命数据 / 劣化趋势 / P-F 间隔 / 运行量 / 试运行结果，
 *   仅写 "RPN=150" / "经验" / "通用模板" 等弱依据 → 阻止提交。
 */
@Component
public class RcmBasisRequired implements BizValidator<RcmDecision> {

    private static final String SOURCE_HINT = "依据须写明来源（厂家要求/寿命数据/劣化趋势/P-F 间隔/运行量/试运行结果）";

    @Override
    public String name() {
        return "RcmBasisRequired";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(RcmDecision target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        check(vs, "pfBasis", "P-F 依据", target.getPfBasis());
        check(vs, "cycleBasis", "周期依据", target.getCycleBasis());
        check(vs, "strategyBasis", "策略依据", target.getStrategyBasis());
        return vs;
    }

    private void check(List<Violation> vs, String field, String label, String value) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            vs.add(Violation.block(name(), field, label + "必填，" + SOURCE_HINT));
            return;
        }
        // 去掉弱依据词、数字、标点后若所剩无几，视为"仅凭 RPN/经验"
        String scrub = text.replaceAll("(?i)(rpn|经验|通用|模板|拍脑袋|大概|大约|可能|根据|依据|参考|结合)", "")
                .replaceAll("[\\s\\d=＝:：,，。.、;；/\\\\()（）]", "");
        if (scrub.length() < 4) {
            vs.add(Violation.block(name(), field,
                    label + "不得只写“RPN/经验/通用模板”，" + SOURCE_HINT));
        }
    }
}
