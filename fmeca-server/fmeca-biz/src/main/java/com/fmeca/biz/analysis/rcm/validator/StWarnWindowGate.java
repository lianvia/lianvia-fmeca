package com.fmeca.biz.analysis.rcm.validator;

import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * P-F 预警窗口门槛（FR-5.4）：
 * warn_window_enough=N 时该策略无效（标红），不允许提交评审。
 * 仅 N 拦截；Y（足够）与 VFY（待验证）放行。
 */
@Component
public class StWarnWindowGate implements BizValidator<RcmStrategy> {

    @Override
    public String name() {
        return "StWarnWindowGate";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SUBMIT);
    }

    @Override
    public List<Violation> validate(RcmStrategy target, ValidatorContext ctx) {
        if ("N".equalsIgnoreCase(nvl(target.getWarnWindowEnough()))) {
            return List.of(Violation.block(name(), "warnWindowEnough",
                    "P-F 预警窗口不足（=否）的策略无效，请先优化任务周期或探测手段使预警窗口足够，再提交评审"));
        }
        return List.of();
    }

    private static String nvl(String s) {
        return s == null ? "" : s.trim();
    }
}
