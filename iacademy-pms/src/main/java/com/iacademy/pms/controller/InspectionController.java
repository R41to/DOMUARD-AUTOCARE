package com.iacademy.pms.controller;

import java.util.List;
import com.iacademy.pms.request.InspectionBulkRequest;
import com.iacademy.pms.request.InspectionUpdateRequest;
import com.iacademy.pms.response.InspectionResponse;
import com.iacademy.pms.service.InspectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments/{appointmentId}/checklist")
@Tag(name = "8. Inspection checklist", description = "GOOD, NEEDS_ATTENTION, NEEDS_REPLACEMENT (or NOT_APPLICABLE) per component.")
public class InspectionController {
    private final InspectionService inspections;
    public InspectionController(InspectionService inspections) { this.inspections = inspections; }

    @GetMapping
    @Operation(summary = "Get the checklist generated when the service was started")
    public List<InspectionResponse> list(@PathVariable @Min(1) long appointmentId) { return inspections.list(appointmentId); }

    @PutMapping("/{resultId}")
    @Operation(summary = "Record the condition of one component")
    public InspectionResponse update(@PathVariable @Min(1) long appointmentId, @PathVariable @Min(1) long resultId,
                                     @Valid @RequestBody InspectionUpdateRequest request) {
        return inspections.update(appointmentId, resultId, request);
    }

    @PutMapping
    @Operation(summary = "Record many components at once")
    public List<InspectionResponse> updateMany(@PathVariable @Min(1) long appointmentId,
                                               @Valid @RequestBody InspectionBulkRequest request) {
        return inspections.updateMany(appointmentId, request);
    }
}
