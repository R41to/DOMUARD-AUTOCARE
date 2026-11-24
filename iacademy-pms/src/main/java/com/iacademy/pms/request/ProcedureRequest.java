package com.iacademy.pms.request;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;

public record ProcedureRequest(
        @Min(1) Long serviceItemId,
        @NotBlank(message = "Describe the procedure performed") @Size(max = 500) String description,
        @DecimalMin(value = "0.00", message = "Cost cannot be negative")
        @Digits(integer = 10, fraction = 2) BigDecimal additionalCost) {}
