package com.fmeca.biz.support.doc;

/**
 * 一条合法状态转移：from + event → to。
 */
public record Transition(DocStatus from, DocEvent event, DocStatus to) {
}
