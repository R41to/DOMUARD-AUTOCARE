package com.iacademy.pms.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AssignMechanicRequest(@NotNull(message = "Mechanic is mandatory") @Min(1) Long mechanicId) {}
