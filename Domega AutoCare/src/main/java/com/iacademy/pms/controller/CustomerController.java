package com.iacademy.pms.controller;

import java.util.List;
import com.iacademy.pms.request.CustomerRequest;
import com.iacademy.pms.response.CustomerResponse;
import com.iacademy.pms.response.VehicleResponse;
import com.iacademy.pms.service.CustomerService;
import com.iacademy.pms.service.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "3. Customers")
public class CustomerController {
    private final CustomerService customers;
    private final VehicleService vehicles;
    public CustomerController(CustomerService customers, VehicleService vehicles) {
        this.customers = customers; this.vehicles = vehicles;
    }

    @GetMapping
    @Operation(summary = "List customers; optional search by name, email or phone")
    public List<CustomerResponse> list(@RequestParam(required = false) String q) { return customers.list(q); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a customer")
    public CustomerResponse create(@Valid @RequestBody CustomerRequest request) { return customers.create(request); }

    @GetMapping("/{id}")
    @Operation(summary = "Get one customer")
    public CustomerResponse get(@PathVariable @Min(1) long id) { return customers.get(id); }

    @PutMapping("/{id}")
    @Operation(summary = "Update a customer")
    public CustomerResponse update(@PathVariable @Min(1) long id, @Valid @RequestBody CustomerRequest request) {
        return customers.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a customer (admin only; blocked while they still have vehicles)")
    public void delete(@PathVariable @Min(1) long id) { customers.delete(id); }

    @GetMapping("/{id}/vehicles")
    @Operation(summary = "List a customer's vehicles")
    public List<VehicleResponse> vehicles(@PathVariable @Min(1) long id) { return vehicles.forCustomer(id); }
}
