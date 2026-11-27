package com.fmeca.biz.analysis.fm.risk;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 风险计算器（M2-02）：BR-6.1.1 ~ 6.1.4、6.1.7 */
class RiskCalculatorTest {

    private RiskResult eval(int s, int o, int d) {
        return RiskCalculator.evaluate(s, o, d, false, RiskThreshold.DEFAULT);
    }

    @Test
    void extremeBoundary200() {
        RiskResult r = eval(8, 5, 5);
        assertEquals(200, r.rpn());
        assertEquals("EXTREME", r.riskLevel());
        assertEquals("URGENT", r.actionPriority());
        assertEquals("Y", r.needRcm());
        assertEquals(0, r.highSeverity());
    }

    @Test
    void highBoundary199() {
        // 200 分但极高阈值抬到 201 → 落 HIGH（即 199 段的上沿行为）
        RiskResult r = RiskCalculator.evaluate(8, 5, 5, false, new RiskThreshold(201, 100, 50));
        assertEquals("HIGH", r.riskLevel());
        assertEquals("PLAN", r.actionPriority());
    }

    @Test
    void highBoundary100() {
        RiskResult r = eval(5, 5, 4);
        assertEquals(100, r.rpn());
        assertEquals("HIGH", r.riskLevel());
        assertEquals("PLAN", r.actionPriority());
        assertEquals("Y", r.needRcm());
    }

    @Test
    void mediumBoundary99() {
        // 99 不是 1~10 内三个整数的乘积，用高阈值 99 验证 100/96 两段
        RiskThreshold t = new RiskThreshold(150, 99, 50);
        assertEquals("HIGH", RiskCalculator.evaluate(5, 5, 4, false, t).riskLevel());
        RiskResult r96 = RiskCalculator.evaluate(8, 4, 3, false, t);
        assertEquals(96, r96.rpn());
        assertEquals("MEDIUM", r96.riskLevel());
        assertEquals("EVAL", r96.actionPriority());
    }

    @Test
    void mediumBoundary50() {
        RiskResult r = eval(5, 5, 2);
        assertEquals(50, r.rpn());
        assertEquals("MEDIUM", r.riskLevel());
        assertEquals("EVAL", r.actionPriority());
        assertEquals("Y", r.needRcm());
    }

    @Test
    void lowBoundary49() {
        RiskResult r = eval(7, 7, 1);
        assertEquals(49, r.rpn());
        assertEquals("LOW", r.riskLevel());
        assertEquals("ROUTINE", r.actionPriority());
        assertEquals("N", r.needRcm());
        assertEquals(0, r.highSeverity());
    }

    @Test
    void redLineHighSeverityWithLowRpn() {
        // S=9,O=1,D=1 → RPN=9：等级仍是 LOW，但高严重度=1、优先级不得为常规
        RiskResult r = eval(9, 1, 1);
        assertEquals(9, r.rpn());
        assertEquals("LOW", r.riskLevel());
        assertEquals(1, r.highSeverity());
        assertEquals("URGENT", r.actionPriority());
        assertEquals("Y", r.needRcm());
    }

    @Test
    void severeConsequenceTriggersRedLine() {
        RiskResult r = RiskCalculator.evaluate(1, 1, 1, true, RiskThreshold.DEFAULT);
        assertEquals(1, r.rpn());
        assertEquals(1, r.highSeverity());
        assertEquals("URGENT", r.actionPriority());
        assertEquals("Y", r.needRcm());
    }

    @Test
    void missingSReturnsNull() {
        assertNull(RiskCalculator.evaluate(null, 4, 4, false, RiskThreshold.DEFAULT));
    }

    @Test
    void missingOReturnsNull() {
        assertNull(RiskCalculator.evaluate(8, null, 4, true, RiskThreshold.DEFAULT));
    }

    @Test
    void missingDReturnsNull() {
        assertNull(RiskCalculator.evaluate(8, 4, null, false, RiskThreshold.DEFAULT));
    }

    @Test
    void customFactoryThresholdsApply() {
        RiskThreshold t = new RiskThreshold(150, 80, 40);
        RiskResult r150 = RiskCalculator.evaluate(5, 5, 6, false, t);
        assertEquals(150, r150.rpn());
        assertEquals("EXTREME", r150.riskLevel());
        assertEquals("URGENT", r150.actionPriority());

        RiskResult r80 = RiskCalculator.evaluate(8, 5, 2, false, t);
        assertEquals(80, r80.rpn());
        assertEquals("HIGH", r80.riskLevel());
        assertEquals("PLAN", r80.actionPriority());

        RiskResult r40 = RiskCalculator.evaluate(4, 10, 1, false, t);
        assertEquals(40, r40.rpn());
        assertEquals("MEDIUM", r40.riskLevel());
        assertEquals("EVAL", r40.actionPriority());

        RiskResult r39 = RiskCalculator.evaluate(4, 3, 3, false, t);
        assertEquals(36, r39.rpn());
        assertEquals("LOW", r39.riskLevel());
        assertEquals("ROUTINE", r39.actionPriority());
        assertEquals("N", r39.needRcm());
    }

    @Test
    void invalidThresholdOrderRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RiskThreshold(100, 200, 50));
        assertThrows(IllegalArgumentException.class, () -> new RiskThreshold(200, 100, 100));
    }
}
