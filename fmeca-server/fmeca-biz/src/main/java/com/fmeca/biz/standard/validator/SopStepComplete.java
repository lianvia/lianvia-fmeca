package com.fmeca.biz.standard.validator;

import com.fmeca.biz.standard.entity.StdSopStep;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** FR-7.3 / BR-6.4.3：SOP 步骤必备字段；工艺参数须带单位与允差（提示级） */
@Component
public class SopStepComplete implements BizValidator<StdSopStep> {

    @Override
    public String name() { return "SopStepComplete"; }

    @Override
    public Set<ValidatorGroup> groups() { return Set.of(ValidatorGroup.SAVE, ValidatorGroup.SUBMIT); }

    @Override
    public List<Violation> validate(StdSopStep target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        required(vs, target.getStepNo(), target.getActivity(), "activity", "作业活动");
        required(vs, target.getStepNo(), target.getKeyPoint(), "keyPoint", "操作要点");
        required(vs, target.getStepNo(), target.getQualityCheck(), "qualityCheck", "质量检查");
        required(vs, target.getStepNo(), target.getAcceptStd(), "acceptStd", "验收标准");
        required(vs, target.getStepNo(), target.getDisposal(), "disposal", "异常处置");
        required(vs, target.getStepNo(), target.getSafetyNote(), "safetyNote", "安全要点");
        required(vs, target.getStepNo(), target.getRecordReq(), "recordReq", "记录要求");
        String param = target.getProcessParam() == null ? "" : target.getProcessParam().trim();
        if (!param.isEmpty()) {
            if (param.matches(".*\\d.*") && !param.matches(".*(℃|°C|K|MPa|bar|mm|cm|m|L|ml|min|h|s|V|A|Hz|%|转|次).*")) {
                vs.add(Violation.hint(name(), "processParam", "工艺参数含数字但未见单位，请补单位与允差"));
            }
            if (param.contains("按规定") || param.contains("按手册")) {
                vs.add(Violation.hint(name(), "processParam", "工艺参数不应写“按规定/按手册”，请写明数值与允差"));
            }
        }
        return vs;
    }

    private void required(List<Violation> vs, Integer stepNo, String value, String field, String label) {
        if (value == null || value.isBlank()) {
            vs.add(Violation.block(name(), field, "第" + stepNo + "步缺少" + label));
        }
    }
}
