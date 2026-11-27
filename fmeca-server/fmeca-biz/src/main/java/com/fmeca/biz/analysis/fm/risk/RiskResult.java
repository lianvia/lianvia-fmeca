package com.fmeca.biz.analysis.fm.risk;

/**
 * 风险计算结果（BR-6.1.1 ~ 6.1.4、6.1.7）。
 *
 * @param rpn            S×O×D
 * @param riskLevel      EXTREME / HIGH / MEDIUM / LOW
 * @param needRcm        是否需进一步 RCM：Y/N
 * @param actionPriority URGENT / PLAN / EVAL / ROUTINE
 * @param highSeverity   高严重度标记：1 / 0（S≥9 或 严重后果=是）
 */
public record RiskResult(Integer rpn,
                         String riskLevel,
                         String needRcm,
                         String actionPriority,
                         Integer highSeverity) {
}
