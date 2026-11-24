package com.iacademy.pms.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.iacademy.pms.entity.PaymentMethod;

public record PaymentResponse(Long id, Long appointmentId, String receiptNumber, BigDecimal amount,
                              PaymentMethod method, String reference, String receivedBy, LocalDateTime paidAt,
                              BillingSummary billing) {}
