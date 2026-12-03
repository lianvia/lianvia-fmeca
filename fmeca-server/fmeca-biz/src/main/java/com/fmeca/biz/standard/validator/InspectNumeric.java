package com.fmeca.biz.standard.validator;

import com.fmeca.biz.standard.entity.StdInspection;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** BR-6.4.1：数值型点检必须有单位与上下限（DB CHECK 兜底） */
@Component
public class InspectNumeric implements BizValidator<StdInspection> {

    @Override
    public String name() { return "InspectNumeric"; }

    @Override
    public Set<ValidatorGroup> groups() { return Set.of(ValidatorGroup.SAVE, ValidatorGroup.SUBMIT); }

    @Override
    public List<Violation> validate(StdInspection target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        if (!"NUMERIC".equals(target.getJudgeType())) {
            return vs;
        }
        if (target.getUnit() == null || target.getUnit().isBlank()) {
            vs.add(Violation.block(name(), "unit", "数值型点检必须填写单位"));
        }
        if (target.getLowerLimit() == null && target.getUpperLimit() == null) {
            vs.add(Violation.block(name(), "lowerLimit", "数值型点检必须填写下限或上限"));
        }
        if (target.getLowerLimit() != null && target.getUpperLimit() != null
                && target.getLowerLimit().compareTo(target.getUpperLimit()) > 0) {
            vs.add(Violation.block(name(), "upperLimit", "下限不得大于上限"));
        }
        return vs;
    }
}
