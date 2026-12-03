package com.fmeca.biz.standard.support;

/**
 * 标准文档状态（02 §6.2）：草稿 / 待评审 / 已发布 / 退回 / 已作废。
 * 与通用 DocStateMachine 分离，避免影响 FMEA/RCM 的 APPROVED/DISABLED 语义。
 */
public enum StdDocStatus {
    DRAFT,
    PENDING,
    PUBLISHED,
    RETURNED,
    OBSOLETE
}
