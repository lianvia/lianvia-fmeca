package com.fmeca.biz.analysis.fm.risk;

import com.fmeca.framework.param.ParamFacade;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 读取当前工厂生效的风险阈值（M2-02）。
 * ParamFacade 已实现「工厂级覆盖 → 全局默认」的取值顺序，这里只做装配与默认值兜底。
 */
@Component
@RequiredArgsConstructor
public class RiskThresholdProvider {

    private final ParamFacade paramFacade;

    public RiskThreshold current() {
        return new RiskThreshold(
                paramFacade.intValue("rpn.extreme"),
                paramFacade.intValue("rpn.high"),
                paramFacade.intValue("rpn.medium"));
    }
}
