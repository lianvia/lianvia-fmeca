package com.fmeca.biz.analysis.fm.risk;

/**
 * 风险计算器（M2-02）——纯 Java，无 Spring 依赖，便于单测。
 *
 * 规则来源 docs/01 §6.1：
 * - BR-6.1.1 RPN = S×O×D，任一分值为空则不计算（返回 null，不能当 0）；
 * - BR-6.1.2 等级：≥极高阈值 EXTREME；≥高阈值 HIGH；≥中阈值 MEDIUM；其余 LOW；
 * - BR-6.1.3 需 RCM：RPN≥中阈值 或 S≥9 或 严重后果=是；
 * - BR-6.1.4 行动优先级：优先处置（RPN≥极高 或 S≥9 或 严重后果=是）> 计划改进（RPN≥高）
 *   > 评估改进（RPN≥中）> 常规控制；
 * - BR-6.1.7 红线：S≥9 或 严重后果=是 → highSeverity=1，且优先级不得落到"常规控制"。
 */
public final class RiskCalculator {

    /** S 达到该值即高严重度（红线） */
    public static final int HIGH_SEVERITY_S = 9;

    private RiskCalculator() {
    }

    /**
     * 计算风险；S/O/D 任一为空返回 {@code null}（对应"显示空而非 0"）。
     *
     * @param s             严重度 1~10，可为空
     * @param o             频度 1~10，可为空
     * @param d             探测度 1~10，可为空
     * @param severe        严重后果是否为"是"
     * @param threshold     当前工厂生效阈值
     */
    public static RiskResult evaluate(Integer s, Integer o, Integer d, boolean severe, RiskThreshold threshold) {
        if (s == null || o == null || d == null) {
            return null;
        }
        RiskThreshold t = threshold == null ? RiskThreshold.DEFAULT : threshold;
        int rpn = s * o * d;

        String level;
        if (rpn >= t.extreme()) {
            level = "EXTREME";
        } else if (rpn >= t.high()) {
            level = "HIGH";
        } else if (rpn >= t.medium()) {
            level = "MEDIUM";
        } else {
            level = "LOW";
        }

        boolean redLine = s >= HIGH_SEVERITY_S || severe;
        String priority;
        if (redLine || rpn >= t.extreme()) {
            priority = "URGENT";
        } else if (rpn >= t.high()) {
            priority = "PLAN";
        } else if (rpn >= t.medium()) {
            priority = "EVAL";
        } else {
            priority = "ROUTINE";
        }

        String needRcm = (rpn >= t.medium() || redLine) ? "Y" : "N";
        return new RiskResult(rpn, level, needRcm, priority, redLine ? 1 : 0);
    }
}
