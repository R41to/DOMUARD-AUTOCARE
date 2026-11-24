package com.iacademy.pms.controller;

import java.time.LocalDate;
import java.util.List;
import com.iacademy.pms.entity.AppointmentStatus;
import com.iacademy.pms.request.*;
import com.iacademy.pms.response.AppointmentResponse;
import com.iacademy.pms.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments")
@Tag(name = "7. Appointments", description = "SCHEDULED -> IN_PROGRESS (start) -> COMPLETED, or CANCELLED.")
public class AppointmentController {
    private final AppointmentService appointments;
    public AppointmentController(AppointmentService appointments) { this.appointments = appointments; }

    @GetMapping
    @Operation(summary = "List appointments by date range, status, vehicle or mechanic (all optional)")
    public List<AppointmentResponse> list(
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) @Min(1) Long vehicleId,
            @RequestParam(required = false) @Min(1) Long mechanicId) {
        return appointments.list(status, from, to, vehicleId, mechanicId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book a PMS appointment (mechanic optional at booking)")
    public AppointmentResponse create(@Valid @RequestBody AppointmentRequest request) {
        return appointments.create(request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one appointment, including its billing summary")
    public AppointmentResponse get(@PathVariable @Min(1) long id) { return appointments.get(id); }

    @PutMapping("/{id}")
    @Operation(summary = "Reschedule, change package or edit notes (only while SCHEDULED)")
    public AppointmentResponse update(@PathVariable @Min(1) long id, @Valid @RequestBody AppointmentUpdateRequest request) {
        return appointments.update(id, request);
    }

    @PutMapping("/{id}/mechanic")
    @Operation(summary = "Assign (or reassign) the mechanic")
    public AppointmentResponse assign(@PathVariable @Min(1) long id, @Valid @RequestBody AssignMechanicRequest request) {
        return appointments.assignMechanic(id, request);
    }

    @PostMapping("/{id}/start")
    @Operation(summary = "Check the vehicle in: records odometer and generates the inspection checklist")
    public AppointmentResponse start(@PathVariable @Min(1) long id, @Valid @RequestBody StartAppointmentRequest request) {
        return appointments.start(id, request);
    }

    @PostMapping("/{id}/complete")
    @Operation(summary = "Complete the service (every checklist item must be filled in)")
    public AppointmentResponse complete(@PathVariable @Min(1) long id) { return appointments.complete(id); }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel a scheduled or in-progress appointment")
    public AppointmentResponse cancel(@PathVariable @Min(1) long id,
                                      @Valid @RequestBody(required = false) CancelAppointmentRequest request) {
        return appointments.cancel(id, request);
    }
}
