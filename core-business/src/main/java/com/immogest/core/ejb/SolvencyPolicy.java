package com.immogest.core.ejb;

import java.math.BigDecimal;

/** RM-02: rent above 33% of household income requires a guarantor or override. */
public final class SolvencyPolicy {
    private static final BigDecimal PERCENT = new BigDecimal("33");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private SolvencyPolicy() {
    }

    public static boolean blocked(BigDecimal monthlyRent, BigDecimal householdIncome, boolean hasGuarantor) {
        if (monthlyRent == null || householdIncome == null || householdIncome.signum() <= 0
                || monthlyRent.signum() < 0) {
            throw new IllegalArgumentException("Invalid rent or household income");
        }
        return !hasGuarantor && monthlyRent.multiply(HUNDRED)
                .compareTo(householdIncome.multiply(PERCENT)) > 0;
    }
}
