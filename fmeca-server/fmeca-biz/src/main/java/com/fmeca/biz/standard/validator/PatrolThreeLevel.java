package com.fmeca.biz.standard.validator;

import com.fmeca.biz.standard.entity.StdPatrol;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** BR-6.4.2：巡检必须有正常范围 + 预警值 + 停机值三级判据 */
@Component
public class PatrolThreeLevel implements BizValidator<StdPatrol> {

    @Override
    public String name() { return "PatrolThreeLevel"; }

    @Override
    public Set<ValidatorGroup> groups() { return Set.of(ValidatorGroup.SAVE, ValidatorGroup.SUBMIT); }

    @Override
    public List<Violation> validate(StdPatrol target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        if (target.getNormalLow() == null || target.getNormalHigh() == null) {
            vs.add(Violation.block(name(), "normalRange", "正常范围上下限必填"));
        }
        if (target.getWarnValue() == null) {
            vs.add(Violation.block(name(), "warnValue", "预警值必填"));
        }
        if (target.getStopValue() == null) {
            vs.add(Violation.block(name(), "stopValue", "停机值必填"));
        }
        if (target.getUnit() == null || target.getUnit().isBlank()) {
            vs.add(Violation.block(name(), "unit", "单位必填，三级判据须同量纲"));
        }
        if (target.getDisposal() == null || target.getDisposal().isBlank()) {
            vs.add(Violation.block(name(), "disposal", "异常处置必填"));
        }
        if (target.getRecordReq() == null || target.getRecordReq().isBlank()) {
            vs.add(Violation.block(name(), "recordReq", "记录要求必填"));
        }
        return vs;
    }
}
