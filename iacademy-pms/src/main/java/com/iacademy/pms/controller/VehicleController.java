package com.iacademy.pms.controller;

import java.util.List;
import com.iacademy.pms.request.VehicleRequest;
import com.iacademy.pms.response.PmsScheduleResponse;
import com.iacademy.pms.response.VehicleHistoryEntry;
import com.iacademy.pms.response.VehicleResponse;
import com.iacademy.pms.service.VehicleHistoryService;
import com.iacademy.pms.service.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/vehicles")
@Tag(name = "4. Vehicles")
public class VehicleController {
    private final VehicleService vehicles;
    private final VehicleHistoryService history;
    public VehicleController(VehicleService vehicles, VehicleHistoryService history) {
        this.vehicles = vehicles; this.history = history;
    }

    @GetMapping
    @Operation(summary = "List vehicles; optional search (plate, make, model, VIN) and customer filter")
    public List<VehicleResponse> list(@RequestParam(required = false) String q,
                                      @RequestParam(required = false) @Min(1) Long customerId) {
        return vehicles.list(q, customerId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a vehicle under a customer")
    public VehicleResponse create(@Valid @RequestBody VehicleRequest request) { return vehicles.create(request); }

    @GetMapping("/{id}")
    @Operation(summary = "Get one vehicle")
    public VehicleResponse get(@PathVariable @Min(1) long id) { return vehicles.get(id); }

    @PutMapping("/{id}")
    @Operation(summary = "Update a vehicle (also transfers it to another customer)")
    public VehicleResponse update(@PathVariable @Min(1) long id, @Valid @RequestBody VehicleRequest request) {
        return vehicles.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a vehicle (admin only; blocked once it has appointments)")
    public void delete(@PathVariable @Min(1) long id) { vehicles.delete(id); }

    @GetMapping("/{id}/history")
    @Operation(summary = "Maintenance history: completed services, newest first")
    public List<VehicleHistoryEntry> history(@PathVariable @Min(1) long id) { return history.history(id); }

    @GetMapping("/{id}/pms-schedule")
    @Operation(summary = "Upcoming PMS schedule: when each package is next due, and what is already booked")
    public PmsScheduleResponse schedule(@PathVariable @Min(1) long id) { return history.schedule(id); }
}
