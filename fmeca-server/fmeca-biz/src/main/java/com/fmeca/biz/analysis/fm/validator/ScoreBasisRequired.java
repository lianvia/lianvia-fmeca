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
 * 评分依据必填（M2-06，对应 01 §7.2.3 U 列与 BR-6.2.14）：
 * 一旦填了 S/O/D，就必须写清"评分及数据依据"，字数不少于 20 字，
 * 且提示用户写明依据文件编号（含版本）与日期，便于复核与追溯。
 */
@Component
public class ScoreBasisRequired implements BizValidator<FmRecord> {

    private static final int MIN_LENGTH = 20;

    @Override
    public String name() {
        return "ScoreBasisRequired";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SAVE);
    }

    @Override
    public List<Violation> validate(FmRecord target, ValidatorContext ctx) {
        boolean scored = target.getS() != null || target.getO() != null || target.getD() != null;
        if (!scored) {
            return List.of();
        }
        String basis = target.getScoreBasis() == null ? "" : target.getScoreBasis().trim();
        if (basis.isEmpty()) {
            return List.of(Violation.block(name(), "scoreBasis",
                    "已填写 S/O/D，必须填写“评分及数据依据”（不少于 20 字），"
                            + "并写明依据文件编号（含版本）与日期，如：Q/WI-2026-012 V1 2026-11-20 振动检测报告"));
        }
        if (basis.length() < MIN_LENGTH) {
            return List.of(Violation.block(name(), "scoreBasis",
                    "“评分及数据依据”不少于 20 字（当前 " + basis.length() + " 字），"
                            + "请写明依据文件编号（含版本）与日期"));
        }
        return List.of();
    }
}
