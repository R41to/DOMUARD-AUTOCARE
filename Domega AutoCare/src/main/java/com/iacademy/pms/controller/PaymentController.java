package com.iacademy.pms.controller;

import java.util.List;
import com.iacademy.pms.request.PaymentRequest;
import com.iacademy.pms.response.BillingSummary;
import com.iacademy.pms.response.PaymentResponse;
import com.iacademy.pms.response.ReceiptResponse;
import com.iacademy.pms.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "10. Payments & receipts")
public class PaymentController {
    private final PaymentService payments;
    public PaymentController(PaymentService payments) { this.payments = payments; }

    @GetMapping("/appointments/{appointmentId}/billing")
    @Operation(summary = "Amount due, paid so far and balance")
    public BillingSummary billing(@PathVariable @Min(1) long appointmentId) { return payments.billing(appointmentId); }

    @GetMapping("/appointments/{appointmentId}/payments")
    @Operation(summary = "List payments for an appointment")
    public List<PaymentResponse> list(@PathVariable @Min(1) long appointmentId) { return payments.list(appointmentId); }

    @PostMapping("/appointments/{appointmentId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record a payment (full or partial) for a completed service; a receipt number is issued")
    public PaymentResponse pay(@PathVariable @Min(1) long appointmentId, @Valid @RequestBody PaymentRequest request) {
        return payments.pay(appointmentId, request);
    }

    @GetMapping("/payments/{paymentId}/receipt")
    @Operation(summary = "Get the receipt for a payment")
    public ReceiptResponse receipt(@PathVariable @Min(1) long paymentId) { return payments.receipt(paymentId); }
}
