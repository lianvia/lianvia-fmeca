package com.fmeca.framework.validation;

/**
 * 校验违规项。
 *
 * @param code   校验器名（与 02 文档 8.3 清单一致，便于对照与排查）
 * @param field  关联字段，可空
 * @param message 给用户的说明
 * @param action 处置方式：阻止保存 / 已自动纠正 / 仅提示确认
 */
public record Violation(String code, String field, String message, Action action) {

    public enum Action {
        /** 阻止保存 */
        BLOCK,
        /** 已按规则修正，保存继续 */
        AUTO_FIX,
        /** 允许继续，但需用户确认留痕 */
        HINT
    }

    public static Violation block(String code, String field, String message) {
        return new Violation(code, field, message, Action.BLOCK);
    }

    public static Violation autoFix(String code, String field, String message) {
        return new Violation(code, field, message, Action.AUTO_FIX);
    }

    public static Violation hint(String code, String field, String message) {
        return new Violation(code, field, message, Action.HINT);
    }
}
