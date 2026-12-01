package com.fmeca.biz.analysis.fm.validator;

import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * O 取证来源必选（M2-06，对应 FR-3.5 / BR-6.2.4）：
 * 频度 O 必须标明取证来源，且只能是 本设备台账 / 同类设备统计 / 厂家寿命数据 / 专家估计，
 * 否则后续周期与备件定额没有可追溯依据。
 */
@Component
public class OEvidenceRequired implements BizValidator<FmRecord> {

    private static final Set<String> SOURCES = Set.of("LEDGER", "PEER", "VENDOR", "EXPERT");

    @Override
    public String name() {
        return "OEvidenceRequired";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SAVE);
    }

    @Override
    public List<Violation> validate(FmRecord target, ValidatorContext ctx) {
        if (target.getO() == null) {
            return List.of();
        }
        String evidence = target.getOEvidence() == null ? "" : target.getOEvidence().trim().toUpperCase();
        if (evidence.isEmpty()) {
            return List.of(Violation.block(name(), "oEvidence",
                    "填写 O 分时必须选择取证来源：本设备台账 / 同类设备统计 / 厂家寿命数据 / 专家估计"));
        }
        if (!SOURCES.contains(evidence)) {
            return List.of(Violation.block(name(), "oEvidence",
                    "O 取证来源取值非法：" + evidence + "（只能是 LEDGER/PEER/VENDOR/EXPERT）"));
        }
        return List.of();
    }
}
