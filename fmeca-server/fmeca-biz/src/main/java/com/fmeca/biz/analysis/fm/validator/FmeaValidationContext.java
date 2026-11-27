package com.fmeca.biz.analysis.fm.validator;

import com.fmeca.framework.validation.ValidatorContext;

import java.time.LocalDate;

/**
 * FMEA 校验上下文：投运日期（判断新设备保护期）与当月参数。
 *
 * @param commissionDate     设备投运日期，可空（空则新设备规则不触发）
 * @param newEquipmentMonths 新设备保护期月数，来自 sys_param `new_equipment.months`
 * @param today              业务日期（统一取服务端当天，便于单测固定）
 */
public record FmeaValidationContext(LocalDate commissionDate,
                                    int newEquipmentMonths,
                                    LocalDate today) implements ValidatorContext {
}
