package com.fmeca.framework.seq;

/**
 * 产线校验：LINE 模式取号前确认产线存在且启用。
 * 接口定义在框架层、实现放业务层（biz），避免框架反向依赖业务域。
 */
public interface LineGuard {

    /**
     * 校验产线可用，不可用时抛业务异常。
     * @param scopeCode 产线编码（md_workshop.node_code，node_level=1）
     */
    void assertLineEnabled(String scopeCode);
}
