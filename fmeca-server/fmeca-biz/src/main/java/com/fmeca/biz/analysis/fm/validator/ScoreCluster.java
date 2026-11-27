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
 * 评分扎堆提醒：S/O/D 全部落在 5~7（最常见的“拍脑袋区间”）且评分依据不足 20 字时，
 * 提交阶段提示用户补充数据来源并确认（不阻止）。
 */
@Component
public class ScoreCluster implements BizValidator<FmRecord> {

    private static final int MIN_BASIS = 20;

    @Override
    public String name() {
        return "ScoreCluster";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(FmRecord target, ValidatorContext ctx) {
        boolean clustered = inCluster(target.getS()) && inCluster(target.getO()) && inCluster(target.getD());
        if (!clustered) {
            return List.of();
        }
        String basis = target.getScoreBasis();
        if (basis == null || basis.trim().length() < MIN_BASIS) {
            return List.of(Violation.hint(name(), "scoreBasis",
                    "S/O/D 均为 5~7，评分依据少于 " + MIN_BASIS + " 字，提交前请补充数据来源并确认"));
        }
        return List.of();
    }

    private boolean inCluster(Integer score) {
        return score != null && score >= 5 && score <= 7;
    }
}
