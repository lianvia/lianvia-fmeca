package com.fmeca.biz.analysis.rcm.validator;

import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * 隐蔽功能 D≥8（BR-6.2.7 / 02 §8.3，跨表校验）：
 * RCM 的 hiddenFunction='Y' 时，源 FMEA 的 D 必须 ≥8。
 * 源 FMEA 的 D 由 RcmDecisionService 依 fm_id 回查后放入 {@link RcmValidationContext}。
 *
 * <p>取不到 D（上下文缺失）时按"无法核实"阻止提交，避免绕过方法纪律。</p>
 */
@Component
public class HiddenFunctionD8 implements BizValidator<RcmDecision> {

    @Override
    public String name() {
        return "HiddenFunctionD8";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(RcmDecision target, ValidatorContext ctx) {
        if (!"Y".equalsIgnoreCase(nvl(target.getHiddenFunction()))) {
            return List.of();
        }
        Integer d = ctx instanceof RcmValidationContext rvc ? rvc.sourceFmeaD() : null;
        if (d == null) {
            return List.of(Violation.block(name(), "hiddenFunction",
                    "隐蔽功能要求源 FMEA 的 D≥8，但无法核实源 FMEA 的 D 值，请检查关联的 FMEA"));
        }
        if (d < 8) {
            return List.of(Violation.block(name(), "hiddenFunction",
                    "隐蔽功能要求 D≥8（源 FMEA 当前 D=" + d + "），请先调整 FMEA 后再提交"));
        }
        return List.of();
    }

    private static String nvl(String s) {
        return s == null ? "" : s.trim();
    }
}
