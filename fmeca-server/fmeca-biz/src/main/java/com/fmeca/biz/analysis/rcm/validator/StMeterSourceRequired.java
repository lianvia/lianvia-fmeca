package com.fmeca.biz.analysis.rcm.validator;

import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 策略计量来源必填（FR-5.2）：
 * 周期单位为 RUN_HOUR / CYCLE_COUNT / EVENT / STATE（运行小时/循环次数/事件/状态触发）时，
 * "计量来源"与"当前累计值"必填——无计量基准则周期无从执行与验证。
 */
@Component
public class StMeterSourceRequired implements BizValidator<RcmStrategy> {

    private static final Set<String> METER_UNITS =
            Set.of("RUN_HOUR", "CYCLE_COUNT", "EVENT", "STATE");

    @Override
    public String name() {
        return "StMeterSourceRequired";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SAVE);
    }

    @Override
    public List<Violation> validate(RcmStrategy target, ValidatorContext ctx) {
        if (!METER_UNITS.contains(nvl(target.getCycleUnit()).toUpperCase())) {
            return List.of();
        }
        List<Violation> vs = new ArrayList<>();
        if (nvl(target.getMeterSource()).isEmpty()) {
            vs.add(Violation.block(name(), "meterSource",
                    "周期单位为运行小时/循环次数/事件/状态触发时，必须填写“计量来源”"));
        }
        if (target.getMeterValue() == null) {
            vs.add(Violation.block(name(), "meterValue",
                    "周期单位为运行小时/循环次数/事件/状态触发时，必须填写“当前累计值”"));
        }
        return vs;
    }

    private static String nvl(String s) {
        return s == null ? "" : s.trim();
    }
}
