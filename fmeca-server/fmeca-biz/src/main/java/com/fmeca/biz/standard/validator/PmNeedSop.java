package com.fmeca.biz.standard.validator;

import com.fmeca.biz.standard.entity.StdPm;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** FR-6.4 / BR-6.4.4：保养必备字段；需要 SOP 时必须关联 SOP 编号 */
@Component
public class PmNeedSop implements BizValidator<StdPm> {

    @Override
    public String name() { return "PmNeedSop"; }

    @Override
    public Set<ValidatorGroup> groups() { return Set.of(ValidatorGroup.SAVE, ValidatorGroup.SUBMIT); }

    @Override
    public List<Violation> validate(StdPm target, ValidatorContext ctx) {
        List<Violation> vs = new ArrayList<>();
        required(vs, target.getTaskContent(), "taskContent", "任务内容");
        required(vs, target.getQualityCheck(), "qualityCheck", "质量检查");
        required(vs, target.getAcceptStd(), "acceptStd", "合格标准");
        required(vs, target.getDisposal(), "disposal", "异常处置");
        required(vs, target.getSafetyReq(), "safetyReq", "安全要求");
        required(vs, target.getRecordReq(), "recordReq", "记录要求");
        if ("Y".equals(target.getNeedSop()) && (target.getSopDocNo() == null || target.getSopDocNo().isBlank())) {
            vs.add(Violation.block(name(), "sopDocNo", "“需要 SOP=是”时必须关联 SOP 编号"));
        }
        return vs;
    }

    private void required(List<Violation> vs, String value, String field, String label) {
        if (value == null || value.isBlank()) {
            vs.add(Violation.block(name(), field, label + "必填"));
        }
    }
}
