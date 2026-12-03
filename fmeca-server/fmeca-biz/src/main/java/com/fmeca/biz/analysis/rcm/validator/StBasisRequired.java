package com.fmeca.biz.analysis.rcm.validator;

import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 策略依据必填且不得"仅凭 RPN/经验"（FR-5.3 / BR-6.3.1，U8）：
 * 有效依据与周期依据在提交时必填；周期依据只写 "RPN=150" / "经验" → 阻止提交。
 */
@Component
public class StBasisRequired implements BizValidator<RcmStrategy> {

    @Override
    public String name() {
        return "StBasisRequired";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(RcmStrategy target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        check(vs, "effectiveBasis", "有效依据", target.getEffectiveBasis());
        check(vs, "cycleBasis", "周期依据", target.getCycleBasis());
        return vs;
    }

    private void check(List<Violation> vs, String field, String label, String value) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            vs.add(Violation.block(name(), field, label + "必填，" + WeakBasis.SOURCE_HINT));
            return;
        }
        if (WeakBasis.isWeak(text)) {
            vs.add(Violation.block(name(), field,
                    label + "不得只写“RPN/经验/通用模板”，" + WeakBasis.SOURCE_HINT));
        }
    }
}
