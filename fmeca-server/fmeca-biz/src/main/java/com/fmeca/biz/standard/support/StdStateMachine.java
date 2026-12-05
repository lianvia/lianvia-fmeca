package com.fmeca.biz.standard.support;

import com.fmeca.common.exception.IllegalTransitionException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 标准文档状态机（M4-01，02 §6.2）：
 * <pre>
 *   DRAFT     + SUBMIT   → PENDING
 *   RETURNED  + SUBMIT   → PENDING
 *   PENDING   + REJECT   → RETURNED
 *   RETURNED  + EDIT     → DRAFT
 *   PENDING   + PUBLISH  → PUBLISHED
 *   PUBLISHED + REVISE   → DRAFT（新版本，旧版 is_current=0）
 *   PUBLISHED + OBSOLETE → OBSOLETE
 *   DRAFT     + FINISH   → PUBLISHED（M7 一键完成，跳过 PENDING）
 *   RETURNED  + FINISH   → PUBLISHED
 *   PENDING   + FINISH   → PUBLISHED（历史待评审数据直接一键完成，不再走发布）
 * </pre>
 * 发布由批次门禁通过后驱动；修订期间旧版保持 PUBLISHED 直至新版发布。
 */
public final class StdStateMachine {

    private record Transition(StdDocStatus from, StdDocEvent event, StdDocStatus to) {
    }

    private static final Map<String, StdDocStatus> INDEX = new HashMap<>();

    static {
        List.of(
                new Transition(StdDocStatus.DRAFT, StdDocEvent.SUBMIT, StdDocStatus.PENDING),
                new Transition(StdDocStatus.RETURNED, StdDocEvent.SUBMIT, StdDocStatus.PENDING),
                new Transition(StdDocStatus.PENDING, StdDocEvent.REJECT, StdDocStatus.RETURNED),
                new Transition(StdDocStatus.RETURNED, StdDocEvent.EDIT, StdDocStatus.DRAFT),
                new Transition(StdDocStatus.PENDING, StdDocEvent.PUBLISH, StdDocStatus.PUBLISHED),
                new Transition(StdDocStatus.PUBLISHED, StdDocEvent.REVISE, StdDocStatus.DRAFT),
                new Transition(StdDocStatus.PUBLISHED, StdDocEvent.OBSOLETE, StdDocStatus.OBSOLETE),
                new Transition(StdDocStatus.DRAFT, StdDocEvent.FINISH, StdDocStatus.PUBLISHED),
                new Transition(StdDocStatus.RETURNED, StdDocEvent.FINISH, StdDocStatus.PUBLISHED),
                new Transition(StdDocStatus.PENDING, StdDocEvent.FINISH, StdDocStatus.PUBLISHED)
        ).forEach(t -> INDEX.put(key(t.from(), t.event()), t.to()));
    }

    private StdStateMachine() {
    }

    public static StdDocStatus next(StdDocStatus from, StdDocEvent event) {
        if (from == null || event == null) {
            throw new IllegalTransitionException(String.valueOf(from), String.valueOf(event));
        }
        StdDocStatus to = INDEX.get(key(from, event));
        if (to == null) {
            throw new IllegalTransitionException(from.name(), event.name());
        }
        return to;
    }

    public static boolean canTransition(StdDocStatus from, StdDocEvent event) {
        return from != null && event != null && INDEX.containsKey(key(from, event));
    }

    private static String key(StdDocStatus from, StdDocEvent event) {
        return from.name() + '#' + event.name();
    }
}
