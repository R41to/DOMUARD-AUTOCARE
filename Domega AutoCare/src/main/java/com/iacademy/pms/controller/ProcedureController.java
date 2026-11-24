package com.iacademy.pms.controller;

import java.util.List;
import com.iacademy.pms.request.ProcedureRequest;
import com.iacademy.pms.response.ProcedureResponse;
import com.iacademy.pms.service.ProcedureService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments/{appointmentId}/procedures")
@Tag(name = "9. Maintenance procedures", description = "What was actually done on the vehicle, plus any additional charges.")
public class ProcedureController {
    private final ProcedureService procedures;
    public ProcedureController(ProcedureService procedures) { this.procedures = procedures; }

    @GetMapping
    @Operation(summary = "List procedures performed")
    public List<ProcedureResponse> list(@PathVariable @Min(1) long appointmentId) { return procedures.list(appointmentId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record a procedure (while the service is in progress)")
    public ProcedureResponse add(@PathVariable @Min(1) long appointmentId, @Valid @RequestBody ProcedureRequest request) {
        return procedures.add(appointmentId, request);
    }

    @DeleteMapping("/{procedureId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a mistakenly recorded procedure (while the service is in progress)")
    public void delete(@PathVariable @Min(1) long appointmentId, @PathVariable @Min(1) long procedureId) {
        procedures.delete(appointmentId, procedureId);
    }
}
