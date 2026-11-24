package com.iacademy.pms.request;

import java.util.List;
import com.iacademy.pms.entity.InspectionStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record InspectionBulkRequest(@NotEmpty @Valid List<Entry> results) {
    public record Entry(
            @NotNull @Min(1) Long resultId,
            @NotNull(message = "Status is mandatory") InspectionStatus status,
            @Size(max = 500) String remarks) {}
}
