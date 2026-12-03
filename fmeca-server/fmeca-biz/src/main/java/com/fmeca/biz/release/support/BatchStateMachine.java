package com.fmeca.biz.release.support;

import com.fmeca.common.exception.IllegalTransitionException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 发布批次状态机：DRAFT → SIGNING → APPROVING → RELEASED/RETURNED */
public final class BatchStateMachine {

    private record Transition(BatchStatus from, BatchEvent event, BatchStatus to) {}

    private static final Map<String, BatchStatus> INDEX = new HashMap<>();

    static {
        List.of(
                new Transition(BatchStatus.DRAFT, BatchEvent.INCLUDE, BatchStatus.DRAFT),
                new Transition(BatchStatus.DRAFT, BatchEvent.TO_SIGN, BatchStatus.SIGNING),
                new Transition(BatchStatus.SIGNING, BatchEvent.TO_APPROVE, BatchStatus.APPROVING),
                new Transition(BatchStatus.APPROVING, BatchEvent.APPROVE, BatchStatus.RELEASED),
                new Transition(BatchStatus.SIGNING, BatchEvent.REJECT, BatchStatus.RETURNED),
                new Transition(BatchStatus.APPROVING, BatchEvent.REJECT, BatchStatus.RETURNED)
        ).forEach(t -> INDEX.put(t.from() + "#" + t.event(), t.to()));
    }

    private BatchStateMachine() {}

    public static BatchStatus next(BatchStatus from, BatchEvent event) {
        BatchStatus to = from == null || event == null ? null : INDEX.get(from + "#" + event);
        if (to == null) throw new IllegalTransitionException(String.valueOf(from), String.valueOf(event));
        return to;
    }

    public static boolean canTransition(BatchStatus from, BatchEvent event) {
        return from != null && event != null && INDEX.containsKey(from + "#" + event);
    }
}
