package com.fmeca.biz.analysis.fm.validator;

import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.framework.validation.BizValidator;
import com.fmeca.framework.validation.ValidatorContext;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.Violation;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * 新设备保护期：投运未满 N 个月（默认 12）的设备不得打 O=1。
 * 规则来源 02 §8.3 / R 系列打分纪律。
 */
@Component
public class NewEquipmentO1 implements BizValidator<FmRecord> {

    @Override
    public String name() {
        return "NewEquipmentO1";
    }

    @Override
    public Set<ValidatorGroup> groups() {
        return Set.of(ValidatorGroup.SAVE);
    }

    @Override
    public List<Violation> validate(FmRecord target, ValidatorContext ctx) {
        if (target.getO() == null || target.getO() != 1) {
            return List.of();
        }
        if (!(ctx instanceof FmeaValidationContext c) || c.commissionDate() == null) {
            return List.of();
        }
        LocalDate cutoff = c.today().minusMonths(c.newEquipmentMonths());
        if (c.commissionDate().isAfter(cutoff)) {
            return List.of(Violation.block(name(), "o",
                    "设备投运未满 " + c.newEquipmentMonths() + " 个月（投运日期 " + c.commissionDate()
                            + "），O 不得取 1，建议取 5~7"));
        }
        return List.of();
    }
}
