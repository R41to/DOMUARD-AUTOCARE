package com.iacademy.pms.controller;

import java.util.List;
import com.iacademy.pms.request.MechanicRequest;
import com.iacademy.pms.response.MechanicResponse;
import com.iacademy.pms.service.MechanicService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/mechanics")
@Tag(name = "6. Mechanics", description = "Staff can view mechanics; only admins add or change them.")
public class MechanicController {
    private final MechanicService mechanics;
    public MechanicController(MechanicService mechanics) { this.mechanics = mechanics; }

    @GetMapping
    @Operation(summary = "List mechanics (activeOnly=true for the assignable ones)")
    public List<MechanicResponse> list(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return mechanics.list(activeOnly);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a mechanic (admin)")
    public MechanicResponse create(@Valid @RequestBody MechanicRequest request) { return mechanics.create(request); }

    @GetMapping("/{id}")
    @Operation(summary = "Get one mechanic")
    public MechanicResponse get(@PathVariable @Min(1) long id) { return mechanics.get(id); }

    @PutMapping("/{id}")
    @Operation(summary = "Update or deactivate a mechanic (admin)")
    public MechanicResponse update(@PathVariable @Min(1) long id, @Valid @RequestBody MechanicRequest request) {
        return mechanics.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a mechanic with no appointment history (admin)")
    public void delete(@PathVariable @Min(1) long id) { mechanics.delete(id); }
}
