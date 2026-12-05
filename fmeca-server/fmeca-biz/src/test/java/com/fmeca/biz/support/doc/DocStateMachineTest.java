package com.fmeca.biz.support.doc;

import com.fmeca.common.exception.IllegalTransitionException;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** M2-08 文档状态机：合法/非法流转矩阵 */
class DocStateMachineTest {

    private static final Set<String> LEGAL = Set.of(
            "DRAFT#SUBMIT", "RETURNED#SUBMIT", "PENDING#APPROVE", "PENDING#REJECT",
            "RETURNED#EDIT", "APPROVED#REVISE", "APPROVED#DISABLE",
            "DRAFT#FINISH", "RETURNED#FINISH", "PENDING#FINISH");

    @Test
    void legalTransitions() {
        assertEquals(DocStatus.PENDING, DocStateMachine.next(DocStatus.DRAFT, DocEvent.SUBMIT));
        assertEquals(DocStatus.PENDING, DocStateMachine.next(DocStatus.RETURNED, DocEvent.SUBMIT));
        assertEquals(DocStatus.APPROVED, DocStateMachine.next(DocStatus.PENDING, DocEvent.APPROVE));
        assertEquals(DocStatus.RETURNED, DocStateMachine.next(DocStatus.PENDING, DocEvent.REJECT));
        assertEquals(DocStatus.DRAFT, DocStateMachine.next(DocStatus.RETURNED, DocEvent.EDIT));
        assertEquals(DocStatus.DRAFT, DocStateMachine.next(DocStatus.APPROVED, DocEvent.REVISE));
        assertEquals(DocStatus.DISABLED, DocStateMachine.next(DocStatus.APPROVED, DocEvent.DISABLE));
        assertEquals(DocStatus.APPROVED, DocStateMachine.next(DocStatus.DRAFT, DocEvent.FINISH));
        assertEquals(DocStatus.APPROVED, DocStateMachine.next(DocStatus.RETURNED, DocEvent.FINISH));
        assertEquals(DocStatus.APPROVED, DocStateMachine.next(DocStatus.PENDING, DocEvent.FINISH));
    }

    @Test
    void draftCannotBeApprovedDirectly() {
        IllegalTransitionException e = assertThrows(IllegalTransitionException.class,
                () -> DocStateMachine.next(DocStatus.DRAFT, DocEvent.APPROVE));
        assertEquals("DRAFT", e.getFrom());
        assertEquals("APPROVE", e.getEvent());
        assertTrue(e.getMessage().contains("DRAFT"));
        assertTrue(e.getMessage().contains("APPROVE"));
    }

    /** 状态 × 事件 全矩阵：只有 10 条合法组合能通过，其余一律抛非法流转 */
    @Test
    void fullMatrixOnlyLegalCombinationsPass() {
        int legalHits = 0;
        for (DocStatus from : DocStatus.values()) {
            for (DocEvent event : DocEvent.values()) {
                String key = from.name() + "#" + event.name();
                if (LEGAL.contains(key)) {
                    assertTrue(DocStateMachine.canTransition(from, event), key);
                    assertNotNull(DocStateMachine.next(from, event), key);
                    legalHits++;
                } else {
                    assertFalse(DocStateMachine.canTransition(from, event), key);
                    assertThrows(IllegalTransitionException.class,
                            () -> DocStateMachine.next(from, event), key);
                }
            }
        }
        assertEquals(LEGAL.size(), legalHits);
    }
}
