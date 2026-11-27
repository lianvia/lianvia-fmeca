package com.fmeca.biz.analysis.fm.validator;

import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.framework.validation.ValidationResult;
import com.fmeca.framework.validation.Violation;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.ValidatorRegistry;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** M2-03 首批校验器：每条规则一个独立用例 */
class FmValidatorsTest {

    private final LocalDate today = LocalDate.of(2026, 11, 27);
    private final FmeaValidationContext newEq = new FmeaValidationContext(today.minusMonths(2), 12, today);
    private final FmeaValidationContext oldEq = new FmeaValidationContext(today.minusMonths(30), 12, today);

    private FmRecord record(int s, int o, int d) {
        FmRecord r = new FmRecord();
        r.setS(s);
        r.setO(o);
        r.setD(d);
        r.setSevereConsequence("N");
        r.setDetection("巡检");
        return r;
    }

    @Test
    void newEquipmentO1BlocksWithinProtectionPeriod() {
        List<Violation> v = new NewEquipmentO1().validate(record(8, 1, 4), newEq);
        assertEquals(1, v.size());
        assertEquals(Violation.Action.BLOCK, v.get(0).action());
        assertTrue(v.get(0).message().contains("5~7"), v.get(0).message());
        assertTrue(new NewEquipmentO1().validate(record(8, 1, 4), oldEq).isEmpty());
    }

    @Test
    void detectionWithoutMeasureBlocksLowD() {
        FmRecord r = record(8, 4, 7);
        r.setDetection("无");
        List<Violation> v = new DetectionWithoutMeasure().validate(r, newEq);
        assertEquals(1, v.size());
        assertEquals("d", v.get(0).field());

        r.setD(9);
        assertTrue(new DetectionWithoutMeasure().validate(r, newEq).isEmpty());
    }

    @Test
    void severeNotAveragedForcesUrgent() {
        FmRecord r = record(9, 1, 1);
        r.setHighSeverity(1);
        r.setActionPriority("ROUTINE");
        List<Violation> v = new SevereNotAveraged().validate(r, newEq);
        assertEquals(1, v.size());
        assertEquals(Violation.Action.AUTO_FIX, v.get(0).action());
        assertEquals("URGENT", r.getActionPriority());

        FmRecord normal = record(5, 4, 4);
        normal.setActionPriority("ROUTINE");
        assertTrue(new SevereNotAveraged().validate(normal, newEq).isEmpty());
    }

    @Test
    void scoreClusterHintsWhenAllScoresInFiveToSeven() {
        FmRecord r = record(5, 6, 7);
        r.setScoreBasis("经验");
        List<Violation> v = new ScoreCluster().validate(r, newEq);
        assertEquals(1, v.size());
        assertEquals(Violation.Action.HINT, v.get(0).action());

        r.setScoreBasis("依据 2026 年故障台账 12 条记录与厂家手册第 4.2 节");
        assertTrue(new ScoreCluster().validate(r, newEq).isEmpty());

        assertTrue(new ScoreCluster().validate(record(9, 6, 7), newEq).isEmpty());
    }

    @Test
    void measureTargetRequiresGoalWhenMeasureFilled() {
        FmRecord r = record(8, 4, 4);
        r.setMeasure("更换为耐高温润滑脂");
        assertEquals(1, new MeasureTarget().validate(r, newEq).size());
        assertEquals(Violation.Action.BLOCK, new MeasureTarget().validate(r, newEq).get(0).action());

        r.setMeasureTarget("O");
        r.setTargetScore(3);
        assertTrue(new MeasureTarget().validate(r, newEq).isEmpty());

        FmRecord noMeasure = record(8, 4, 4);
        assertTrue(new MeasureTarget().validate(noMeasure, newEq).isEmpty());
    }

    /** 执行器：同阶段多条规则一次返回全部违规项，而不是首个 */
    @Test
    void registryCollectsAllBlockingViolations() {
        ValidatorRegistry registry = new ValidatorRegistry(List.of(
                new NewEquipmentO1(), new DetectionWithoutMeasure(), new SevereNotAveraged(),
                new ScoreCluster(), new MeasureTarget()));
        FmRecord r = record(9, 1, 7);
        r.setDetection("无");
        r.setHighSeverity(1);
        r.setActionPriority("ROUTINE");

        ValidationResult result = registry.validate(ValidatorGroup.SAVE, r, newEq);
        assertEquals(3, result.violations().size());
        assertTrue(result.blocked());
        assertFalse(result.violations().stream().anyMatch(v -> v.action() == Violation.Action.HINT));

        // SUBMIT 阶段只跑提交类校验器，不重复跑 SAVE 类
        r.setMeasure("补脂");
        ValidationResult submit = registry.validate(ValidatorGroup.SUBMIT, r, newEq);
        assertEquals(1, submit.violations().size());
        assertEquals("MeasureTarget", submit.violations().get(0).code());
    }
}
