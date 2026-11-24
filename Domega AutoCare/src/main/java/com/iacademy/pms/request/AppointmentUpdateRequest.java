package com.iacademy.pms.request;

import java.time.LocalDateTime;
import jakarta.validation.constraints.*;

public record AppointmentUpdateRequest(
        @NotNull @Min(1) Long packageId,
        @NotNull LocalDateTime scheduledAt,
        @Size(max = 500) String notes) {}
