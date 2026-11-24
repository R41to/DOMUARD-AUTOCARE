package com.iacademy.pms.request;

import com.iacademy.pms.entity.InspectionStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InspectionUpdateRequest(
        @NotNull(message = "Status is mandatory") InspectionStatus status,
        @Size(max = 500) String remarks) {}
