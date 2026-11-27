package com.fmeca.biz.analysis.fm.risk;

/**
 * 风险阈值（来自 sys_param，工厂级优先）。
 * 默认值与 R__param_seed.sql 一致：200 / 100 / 50。
 */
public record RiskThreshold(int extreme, int high, int medium) {

    public static final RiskThreshold DEFAULT = new RiskThreshold(200, 100, 50);

    public RiskThreshold {
        if (!(medium < high && high < extreme)) {
            throw new IllegalArgumentException(
                    "风险阈值必须满足 中 < 高 < 极高，当前：" + medium + "/" + high + "/" + extreme);
        }
    }
}
