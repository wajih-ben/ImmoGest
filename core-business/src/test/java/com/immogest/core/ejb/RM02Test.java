package com.immogest.core.ejb;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RM02Test {
    @Test
    void exactlyThirtyThreePercentIsAllowed() {
        assertFalse(SolvencyPolicy.blocked(new BigDecimal("3300"), new BigDecimal("10000"), false));
    }

    @Test
    void aboveThirtyThreePercentWithoutGuarantorIsBlocked() {
        assertTrue(SolvencyPolicy.blocked(new BigDecimal("3300.01"), new BigDecimal("10000"), false));
    }

    @Test
    void guarantorAllowsTheSameRent() {
        assertFalse(SolvencyPolicy.blocked(new BigDecimal("4000"), new BigDecimal("10000"), true));
    }
}
