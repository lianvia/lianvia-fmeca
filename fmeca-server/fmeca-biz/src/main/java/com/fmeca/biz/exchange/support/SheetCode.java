package com.fmeca.biz.exchange.support;

import com.fmeca.common.exception.BizException;

/**
 * 导入表代码（M5-01）。URL 里的 {sheet} 取 code（大小写不敏感）。
 * 01 表在旧 Excel 里含设备与部件两段，系统拆为 01E / 01C 两个导入器。
 */
public enum SheetCode {
    EQUIPMENT("01E", "01_设备与部件（设备）"),
    COMPONENT("01C", "01_设备与部件（部件）"),
    FMEA("02", "02_功能与FMEA"),
    RCM("03", "03_RCM决策"),
    STRATEGY("04", "04_策略与周期");

    private final String code;
    private final String label;

    SheetCode(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static SheetCode of(String text) {
        String t = text == null ? "" : text.trim().toUpperCase();
        for (SheetCode s : values()) {
            if (s.code.equals(t)) {
                return s;
            }
        }
        throw new BizException("IMPORT_SHEET_INVALID", "未知导入表代码：" + text + "（可用：01E/01C/02/03/04）");
    }
}
