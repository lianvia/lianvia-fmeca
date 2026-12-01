package com.fmeca.common.exception;

/**
 * 非法状态流转（M2-08）。
 * 全局异常处理器捕获后返回 HTTP 400 + code=ILLEGAL_TRANSITION，
 * 与 BizException（HTTP 200）区分：这是"前置状态不允许该动作"的强约束。
 */
public class IllegalTransitionException extends RuntimeException {

    private final String from;
    private final String event;

    public IllegalTransitionException(String from, String event) {
        super("非法状态流转：" + from + " 不允许执行 " + event);
        this.from = from;
        this.event = event;
    }

    public String getFrom() {
        return from;
    }

    public String getEvent() {
        return event;
    }
}
