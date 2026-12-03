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

/** BR-6.4.1：禁止"适量/正常/完好"作为唯一判据；BR-6.4.4 异常处置必填 */
@Component
public class InspectVague implements BizValidator<StdInspection> {

    private static final List<String> VAGUE = List.of("适量", "正常", "完好", "按规定", "按手册", "良好");

    @Override
    public String name() { return "InspectVague"; }

    @Override
    public Set<ValidatorGroup> groups() { return Set.of(ValidatorGroup.SAVE, ValidatorGroup.SUBMIT); }

    @Override
    public List<Violation> validate(StdInspection target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        String text = target.getJudgeText() == null ? "" : target.getJudgeText().trim();
        if (text.isEmpty()) {
            vs.add(Violation.block(name(), "judgeText", "合格标准/限值必填"));
        } else {
            boolean hasDigit = text.chars().anyMatch(Character::isDigit);
            if (!hasDigit && VAGUE.stream().anyMatch(text::contains)) {
                vs.add(Violation.block(name(), "judgeText", "不得仅以“适量/正常/完好”等模糊词作为判据，请量化限值"));
            }
        }
        if (target.getDisposal() == null || target.getDisposal().isBlank()) {
            vs.add(Violation.block(name(), "disposal", "异常处置/升级必填（含时限）"));
        }
        if (target.getRecordReq() == null || target.getRecordReq().isBlank()) {
            vs.add(Violation.block(name(), "recordReq", "记录要求必填"));
        }
        return vs;
    }
}
