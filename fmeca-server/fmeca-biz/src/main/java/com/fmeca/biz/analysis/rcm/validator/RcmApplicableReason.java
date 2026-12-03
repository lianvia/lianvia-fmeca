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
 * 三态适用性选"否"必填理由（FR-4.3 / M/O/Q 列）：
 * state / restore / replace 任一适用性=N 时，对应描述字段必填理由。
 */
@Component
public class RcmApplicableReason implements BizValidator<RcmDecision> {

    @Override
    public String name() {
        return "RcmApplicableReason";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(RcmDecision target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        if ("N".equalsIgnoreCase(nvl(target.getStateTaskApplicable())) && textEmpty(target.getStateTaskDesc())) {
            vs.add(Violation.block(name(), "stateTaskDesc", "状态任务适用性=否，必须填写理由"));
        }
        if ("N".equalsIgnoreCase(nvl(target.getRestoreTaskApplicable())) && textEmpty(target.getRestoreTaskDesc())) {
            vs.add(Violation.block(name(), "restoreTaskDesc", "恢复任务适用性=否，必须填写理由"));
        }
        if ("N".equalsIgnoreCase(nvl(target.getReplaceTaskApplicable())) && textEmpty(target.getReplaceTaskDesc())) {
            vs.add(Violation.block(name(), "replaceTaskDesc", "更换任务适用性=否，必须填写理由"));
        }
        return vs;
    }

    private static boolean textEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String nvl(String s) {
        return s == null ? "" : s.trim();
    }
}
