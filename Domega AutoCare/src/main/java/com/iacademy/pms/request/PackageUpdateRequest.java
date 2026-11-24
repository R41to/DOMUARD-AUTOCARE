package com.iacademy.pms.request;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;

public record PackageUpdateRequest(
        @NotBlank @Size(max = 80) String name,
        @Size(max = 500) String description,
        @NotNull(message = "Price is mandatory") @DecimalMin(value = "0.00", message = "Price cannot be negative")
        @Digits(integer = 10, fraction = 2, message = "Price allows up to 2 decimal places") BigDecimal price,
        @Min(value = 1, message = "Interval must be at least 1 km") int intervalKm,
        @Min(value = 1, message = "Interval must be at least 1 month") int intervalMonths,
        @Min(value = 15, message = "Duration must be at least 15 minutes") @Max(value = 1440) int durationMinutes,
        boolean active) {}
