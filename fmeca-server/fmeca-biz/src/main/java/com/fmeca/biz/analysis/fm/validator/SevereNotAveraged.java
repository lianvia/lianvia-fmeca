package com.fmeca.biz.analysis.fm.validator;

import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * 高严重度红线兜底（BR-6.1.7）：S≥9 或严重后果=是时，行动优先级不得为“常规控制”。
 * 这里不阻止保存，而是就地改成 URGENT 并返回 AUTO_FIX 违规项留痕。
 */
@Component
public class SevereNotAveraged implements BizValidator<FmRecord> {

    @Override
    public String name() {
        return "SevereNotAveraged";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SAVE);
    }

    @Override
    public List<Violation> validate(FmRecord target, ValidatorContext ctx) {
        boolean redLine = (target.getS() != null && target.getS() >= 9)
                || "Y".equals(target.getSevereConsequence())
                || Integer.valueOf(1).equals(target.getHighSeverity());
        if (redLine && "ROUTINE".equals(target.getActionPriority())) {
            target.setActionPriority("URGENT");
            target.setHighSeverity(1);
            return List.of(Violation.autoFix(name(), "actionPriority",
                    "高严重度（S≥9 或严重后果=是）不得落为常规控制，已强制改为优先处置（URGENT）"));
        }
        return List.of();
    }
}
