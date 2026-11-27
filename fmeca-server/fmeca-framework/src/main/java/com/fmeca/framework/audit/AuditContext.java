package com.fmeca.framework.audit;

import java.util.Map;

/**
 * 审计上下文（ThreadLocal）。
 * 业务方法在改动数据前调用 {@link #snapshotBefore(Object)}，切面在方法返回后做差集。
 */
public final class AuditContext {

    private static final ThreadLocal<Map<String, Object>> BEFORE = new ThreadLocal<>();
    private static final ThreadLocal<Map<String, Object>> AFTER = new ThreadLocal<>();
    private static final ThreadLocal<String> BIZ_NO = new ThreadLocal<>();

    private AuditContext() {
    }

    /** 记录修改前快照（必须在字段被改动之前调用） */
    public static void snapshotBefore(Object entity) {
        BEFORE.set(AuditSupport.toMap(entity));
    }

    /** 显式指定修改后快照（不设置则用方法返回值） */
    public static void snapshotAfter(Object entity) {
        AFTER.set(AuditSupport.toMap(entity));
    }

    public static void bizNo(String bizNo) {
        BIZ_NO.set(bizNo);
    }

    static Map<String, Object> getBefore() {
        return BEFORE.get();
    }

    static Map<String, Object> getAfter() {
        return AFTER.get();
    }

    static String getBizNo() {
        return BIZ_NO.get();
    }

    /** 切面在 finally 调用，避免线程复用串数据 */
    public static void clear() {
        BEFORE.remove();
        AFTER.remove();
        BIZ_NO.remove();
    }
}
