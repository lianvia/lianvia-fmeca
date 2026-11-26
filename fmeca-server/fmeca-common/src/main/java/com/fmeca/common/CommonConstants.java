package com.fmeca.common;

/**
 * 通用层入口占位。
 * 通用层只放 Result / BizException / 枚举 / 工具类，不依赖任何 Spring 业务组件。
 */
public final class CommonConstants {

    private CommonConstants() {
    }

    /** traceId 写入 MDC 与响应头的 key */
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /** Redis key 统一前缀，避免与同实例其它项目冲突 */
    public static final String REDIS_KEY_PREFIX = "fmeca:";
}
