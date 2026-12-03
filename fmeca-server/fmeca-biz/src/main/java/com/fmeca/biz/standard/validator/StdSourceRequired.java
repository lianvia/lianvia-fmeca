package com.fmeca.biz.standard.validator;

import com.fmeca.biz.standard.entity.StdInspection;
import com.fmeca.biz.standard.entity.StdLube;
import com.fmeca.biz.standard.entity.StdPatrol;
import com.fmeca.biz.standard.entity.StdPm;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** BR-6.4.5：每条标准必须有标准来源/版本（四类正文统一口径） */
@Component
public class StdSourceRequired implements BizValidator<Object> {

    @Override
    public String name() { return "StdSourceRequired"; }

    @Override
    public Set<ValidatorGroup> groups() { return Set.of(ValidatorGroup.SAVE, ValidatorGroup.SUBMIT); }

    @Override
    public List<Violation> validate(Object target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        String source = null;
        if (target instanceof StdInspection i) source = i.getSourceDoc();
        else if (target instanceof StdPatrol p) source = p.getSourceDoc();
        else if (target instanceof StdLube l) source = l.getSourceDoc();
        else if (target instanceof StdPm p) source = p.getSourceDoc();
        else return vs;
        if (source == null || source.isBlank()) {
            vs.add(Violation.block(name(), "sourceDoc", "标准来源/版本必填"));
        }
        return vs;
    }
}
