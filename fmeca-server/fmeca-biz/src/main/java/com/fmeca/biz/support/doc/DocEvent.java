package com.fmeca.biz.support.doc;

/**
 * 单据动作事件（M2-08）。
 */
public enum DocEvent {
    /** 提交审批：DRAFT/RETURNED → PENDING */
    SUBMIT,
    /** 批准：PENDING → APPROVED */
    APPROVE,
    /** 退回：PENDING → RETURNED */
    REJECT,
    /** 修订：APPROVED → DRAFT（版本号递增） */
    REVISE,
    /** 编辑退回件：RETURNED → DRAFT */
    EDIT,
    /** 停用：APPROVED → DISABLED */
    DISABLE,
    /** 一键完成（M7 简易工具）：DRAFT/RETURNED → APPROVED，跳过 PENDING 中间态 */
    FINISH
}
