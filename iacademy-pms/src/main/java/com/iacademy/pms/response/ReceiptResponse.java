package com.iacademy.pms.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.iacademy.pms.entity.PaymentMethod;

/** Printable receipt data for one payment. The front end decides how to render it. */
public record ReceiptResponse(String receiptNumber, LocalDateTime issuedAt, String receivedBy,
                              Long appointmentId, LocalDateTime serviceDate,
                              String customerName, String customerPhone,
                              String plateNumber, String vehicle, Integer odometerKm,
                              String packageName, String mechanicName,
                              List<Line> lines, BigDecimal total,
                              BigDecimal amountPaid, PaymentMethod method, String reference,
                              BigDecimal totalPaidToDate, BigDecimal balance,
                              BillingSummary.PaymentStatus paymentStatus) {
    public record Line(String description, BigDecimal amount) {}
}
