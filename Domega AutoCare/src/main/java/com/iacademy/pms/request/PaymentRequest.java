package com.iacademy.pms.request;

import java.math.BigDecimal;
import com.iacademy.pms.entity.PaymentMethod;
import jakarta.validation.constraints.*;

public record PaymentRequest(
        @NotNull(message = "Amount is mandatory") @DecimalMin(value = "0.01", message = "Amount must be at least 0.01")
        @Digits(integer = 10, fraction = 2, message = "Amount allows up to 2 decimal places") BigDecimal amount,
        @NotNull(message = "Payment method is mandatory") PaymentMethod method,
        @Size(max = 100) String reference) {}
