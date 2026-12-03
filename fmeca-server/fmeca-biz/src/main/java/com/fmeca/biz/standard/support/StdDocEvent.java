package com.fmeca.biz.standard.support;

/** 标准文档状态机事件（02 §6.2） */
public enum StdDocEvent {
    SUBMIT,
    REJECT,
    EDIT,
    PUBLISH,
    REVISE,
    OBSOLETE
}
