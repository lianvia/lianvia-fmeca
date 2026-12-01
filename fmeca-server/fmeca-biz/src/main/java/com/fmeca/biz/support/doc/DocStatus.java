package com.fmeca.biz.support.doc;

/**
 * 单据状态（M2-08）。与 fm_record.status 的取值一致。
 */
public enum DocStatus {
    /** 草稿：可编辑、可提交 */
    DRAFT,
    /** 待审批：已提交，等待审批 */
    PENDING,
    /** 已批准：只读业务字段，修改需复核 */
    APPROVED,
    /** 已退回：可编辑后重新提交 */
    RETURNED,
    /** 已停用 */
    DISABLED
}
