package com.fmeca.framework.factory;

/**
 * 当前工厂上下文（ThreadLocal）。
 * 由 FactoryInterceptor 在请求进入时写入、请求结束时清理；
 * MyBatis-Plus 的行级拦截器从这里取 factory_id 注入 SQL。
 */
public final class FactoryContext {

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();

    private FactoryContext() {
    }

    public static Long get() {
        return CURRENT.get();
    }

    public static void set(Long factoryId) {
        CURRENT.set(factoryId);
    }

    /** 取当前工厂，取不到直接抛错（宁可失败，也不允许无厂查询/写入） */
    public static Long require() {
        Long id = CURRENT.get();
        if (id == null) {
            throw new IllegalStateException("当前请求未设置工厂上下文，请先选择工厂（X-Factory-Id）");
        }
        return id;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
