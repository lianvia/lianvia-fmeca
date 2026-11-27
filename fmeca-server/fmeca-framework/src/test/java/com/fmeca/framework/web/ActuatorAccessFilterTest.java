package com.fmeca.framework.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** /actuator 内网判定（M0-09） */
class ActuatorAccessFilterTest {

    @Test
    void allowsLoopbackAndPrivateRanges() {
        assertTrue(ActuatorAccessFilter.isInternal("127.0.0.1"));
        assertTrue(ActuatorAccessFilter.isInternal("127.0.1.5"));
        assertTrue(ActuatorAccessFilter.isInternal("10.20.30.40"));
        assertTrue(ActuatorAccessFilter.isInternal("172.16.0.9"));
        assertTrue(ActuatorAccessFilter.isInternal("172.31.255.254"));
        assertTrue(ActuatorAccessFilter.isInternal("192.168.56.10"));
        assertTrue(ActuatorAccessFilter.isInternal("169.254.1.1"));
        assertTrue(ActuatorAccessFilter.isInternal("::1"));
        assertTrue(ActuatorAccessFilter.isInternal("0:0:0:0:0:0:0:1"));
        assertTrue(ActuatorAccessFilter.isInternal("fe80::1%eth0"));
        assertTrue(ActuatorAccessFilter.isInternal("::ffff:192.168.1.5"));
    }

    @Test
    void rejectsPublicOrInvalid() {
        assertFalse(ActuatorAccessFilter.isInternal("8.8.8.8"));
        assertFalse(ActuatorAccessFilter.isInternal("172.32.0.1"));
        assertFalse(ActuatorAccessFilter.isInternal("11.0.0.1"));
        assertFalse(ActuatorAccessFilter.isInternal("2001:db8::1"));
        assertFalse(ActuatorAccessFilter.isInternal(null));
        assertFalse(ActuatorAccessFilter.isInternal(""));
        assertFalse(ActuatorAccessFilter.isInternal("not-an-ip"));
    }
}
