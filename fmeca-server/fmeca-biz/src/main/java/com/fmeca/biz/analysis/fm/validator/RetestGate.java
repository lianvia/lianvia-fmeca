package com.fmeca.biz.analysis.fm.validator;

import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 复评前置门禁（M2-07，对应 BR-6.2.12 / 02 §8.3 RetestGate）：
 * 1. 复评 S/O/D 必须三项同时填写；
 * 2. 填复评分前必须有"措施完成验证日期"，且不得晚于今天；
 * 3. 日期校验不过时直接阻止保存，避免出现"未落地先复评"的记录。
 */
@Component
public class RetestGate implements BizValidator<FmRecord> {

    @Override
    public String name() {
        return "RetestGate";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SAVE);
    }

    @Override
    public List<Violation> validate(FmRecord target, ValidatorContext ctx) {
        boolean anyRetest = target.getRetestS() != null
                || target.getRetestO() != null
                || target.getRetestD() != null;
        if (!anyRetest) {
            return List.of();
        }
        List<Violation> violations = new ArrayList<>();
        boolean complete = target.getRetestS() != null
                && target.getRetestO() != null
                && target.getRetestD() != null;
        if (!complete) {
            violations.add(Violation.block(name(), "retestS",
                    "复评 S/O/D 必须三项同时填写（当前只填了部分分值）"));
        }
        LocalDate verified = target.getMeasureVerifiedDate();
        if (verified == null) {
            violations.add(Violation.block(name(), "measureVerifiedDate",
                    "填复评分前必须填写“措施完成验证日期”（不得晚于今天）"));
        } else if (verified.isAfter(LocalDate.now())) {
            violations.add(Violation.block(name(), "measureVerifiedDate",
                    "措施完成验证日期不能晚于今天（" + verified + "），请先完成措施验证再复评"));
        }
        return violations;
    }
}
