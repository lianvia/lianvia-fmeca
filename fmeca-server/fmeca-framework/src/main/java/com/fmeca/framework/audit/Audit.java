package com.fmeca.framework.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 审计注解（M0-07）。
 * 标在业务方法上，切面在成功后写一条 sys_audit_log。
 *
 * before/after 取值约定：
 * - before：业务方法在"修改前"调用 {@link AuditContext#snapshotBefore(Object)} 记录快照；
 * - after：优先取 {@link AuditContext#snapshotAfter(Object)}，未设置则取方法返回值。
 * 两者都会转成 Map 做差集，仅落库发生变化的字段。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {

    /** 业务类型，如 EQ / STD / RCM / ROUTE */
    String bizType();

    /** 动作：CREATE/UPDATE/DELETE/SUBMIT/APPROVE/REJECT/PUBLISH/OBSOLETE/IMPORT/EXPORT */
    String action();

    /** 业务主键所在的参数名（如 id）；留空则取返回值上的 bizId 字段 */
    String bizIdParam() default "";

    /** 业务编号所在参数名（如 eqNo）；留空则不记录 */
    String bizNoParam() default "";
}
