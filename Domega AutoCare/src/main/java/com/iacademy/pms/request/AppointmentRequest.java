package com.iacademy.pms.request;

import java.time.LocalDateTime;
import jakarta.validation.constraints.*;

public record AppointmentRequest(
        @NotNull(message = "Vehicle is mandatory") @Min(1) Long vehicleId,
        @NotNull(message = "Package is mandatory") @Min(1) Long packageId,
        @Min(1) Long mechanicId,
        @NotNull(message = "Schedule date/time is mandatory") LocalDateTime scheduledAt,
        @Size(max = 500) String notes) {}
