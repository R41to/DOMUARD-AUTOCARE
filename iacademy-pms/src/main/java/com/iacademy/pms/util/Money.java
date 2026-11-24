package com.iacademy.pms.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    private Money() {}
    public static final BigDecimal ZERO = new BigDecimal("0.00");
    /** Always 2 decimal places (SQLite may hand back 1500.0 or 1500). */
    public static BigDecimal of(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }
}
