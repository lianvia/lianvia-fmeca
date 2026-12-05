package com.fmeca.biz.support.doc;

import com.fmeca.common.exception.IllegalTransitionException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 文档状态机（M2-08）：静态转移表，查不到的组合一律视为非法流转。
 *
 * 合法流转：
 * <pre>
 *   DRAFT    + SUBMIT  → PENDING
 *   RETURNED + SUBMIT  → PENDING
 *   PENDING  + APPROVE → APPROVED
 *   PENDING  + REJECT  → RETURNED
 *   RETURNED + EDIT    → DRAFT
 *   APPROVED + REVISE  → DRAFT
 *   APPROVED + DISABLE → DISABLED
 *   DRAFT    + FINISH  → APPROVED（M7 一键完成，跳过 PENDING）
 *   RETURNED + FINISH  → APPROVED
 *   PENDING  + FINISH  → APPROVED（历史待评审数据直接一键完成，不再走批准）
 * </pre>
 */
public final class DocStateMachine {

    private static final List<Transition> TABLE = List.of(
            new Transition(DocStatus.DRAFT, DocEvent.SUBMIT, DocStatus.PENDING),
            new Transition(DocStatus.RETURNED, DocEvent.SUBMIT, DocStatus.PENDING),
            new Transition(DocStatus.PENDING, DocEvent.APPROVE, DocStatus.APPROVED),
            new Transition(DocStatus.PENDING, DocEvent.REJECT, DocStatus.RETURNED),
            new Transition(DocStatus.RETURNED, DocEvent.EDIT, DocStatus.DRAFT),
            new Transition(DocStatus.APPROVED, DocEvent.REVISE, DocStatus.DRAFT),
            new Transition(DocStatus.APPROVED, DocEvent.DISABLE, DocStatus.DISABLED),
            new Transition(DocStatus.DRAFT, DocEvent.FINISH, DocStatus.APPROVED),
            new Transition(DocStatus.RETURNED, DocEvent.FINISH, DocStatus.APPROVED),
            new Transition(DocStatus.PENDING, DocEvent.FINISH, DocStatus.APPROVED)
    );

    private static final Map<String, DocStatus> INDEX = new HashMap<>();

    static {
        for (Transition t : TABLE) {
            INDEX.put(key(t.from(), t.event()), t.to());
        }
    }

    private DocStateMachine() {
    }

    /**
     * 按事件推进状态。
     *
     * @throws IllegalTransitionException 当前状态不允许该事件
     */
    public static DocStatus next(DocStatus from, DocEvent event) {
        if (from == null || event == null) {
            throw new IllegalTransitionException(String.valueOf(from), String.valueOf(event));
        }
        DocStatus to = INDEX.get(key(from, event));
        if (to == null) {
            throw new IllegalTransitionException(from.name(), event.name());
        }
        return to;
    }

    /** 该状态是否允许执行该事件 */
    public static boolean canTransition(DocStatus from, DocEvent event) {
        return from != null && event != null && INDEX.containsKey(key(from, event));
    }

    private static String key(DocStatus from, DocEvent event) {
        return from.name() + '#' + event.name();
    }
}
