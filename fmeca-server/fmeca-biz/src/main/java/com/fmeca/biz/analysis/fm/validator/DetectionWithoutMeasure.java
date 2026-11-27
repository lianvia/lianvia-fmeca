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
 * 探测措施与 D 的一致性：现有探测措施为“无”（或为空）时，D 不得小于 9。
 */
@Component
public class DetectionWithoutMeasure implements BizValidator<FmRecord> {

    @Override
    public String name() {
        return "DetectionWithoutMeasure";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SAVE);
    }

    @Override
    public List<Violation> validate(FmRecord target, ValidatorContext ctx) {
        String detection = target.getDetection();
        boolean none = detection == null || detection.isBlank() || "无".equals(detection.trim());
        if (none && target.getD() != null && target.getD() < 9) {
            return List.of(Violation.block(name(), "d",
                    "现有探测措施为“无”时 D 不得小于 9（当前 D=" + target.getD() + "）"));
        }
        return List.of();
    }
}
