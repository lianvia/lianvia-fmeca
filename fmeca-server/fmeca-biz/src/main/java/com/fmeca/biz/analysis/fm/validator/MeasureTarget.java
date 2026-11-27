package com.fmeca.biz.analysis.fm.validator;

import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * 改进措施闭环要求：填了建议改进措施，就必须给出改进目标（S/O/D/COMBO）与目标分值，
 * 否则提交后被要求整改时无法验证效果。
 */
@Component
public class MeasureTarget implements BizValidator<FmRecord> {

    @Override
    public String name() {
        return "MeasureTarget";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(FmRecord target, ValidatorContext ctx) {
        boolean hasMeasure = target.getMeasure() != null && !target.getMeasure().isBlank();
        boolean noTarget = target.getMeasureTarget() == null || target.getMeasureTarget().isBlank();
        boolean noScore = target.getTargetScore() == null;
        if (hasMeasure && (noTarget || noScore)) {
            return List.of(Violation.block(name(), "measureTarget",
                    "已填改进措施时必须同时给出改进目标（S/O/D/COMBO）与目标分值"));
        }
        return List.of();
    }
}
