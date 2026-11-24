package com.iacademy.pms.response;

import java.math.BigDecimal;

public record BillingSummary(BigDecimal packagePrice, BigDecimal additionalCharges, BigDecimal total,
                             BigDecimal totalPaid, BigDecimal balance, PaymentStatus paymentStatus) {
    public enum PaymentStatus { UNPAID, PARTIAL, PAID }
}
