package com.iacademy.pms.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StartAppointmentRequest(
        @NotNull(message = "Odometer reading is mandatory") @Min(value = 0, message = "Odometer cannot be negative") Integer odometerKm) {}
