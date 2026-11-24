package com.iacademy.pms.controller;

import java.util.List;
import com.iacademy.pms.entity.PackageTier;
import com.iacademy.pms.request.PackageUpdateRequest;
import com.iacademy.pms.request.ServiceItemRequest;
import com.iacademy.pms.response.PackageResponse;
import com.iacademy.pms.response.ServiceItemResponse;
import com.iacademy.pms.service.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "5. PMS packages & service items", description = "Basic, Standard and Full PMS. Changes are admin-only.")
public class PackageController {
    private final CatalogService catalog;
    public PackageController(CatalogService catalog) { this.catalog = catalog; }

    @GetMapping("/packages")
    @Operation(summary = "List the three PMS packages with prices")
    public List<PackageResponse> packages() { return catalog.listPackages(); }

    @GetMapping("/packages/{id}")
    @Operation(summary = "Get one package")
    public PackageResponse get(@PathVariable @Min(1) long id) { return catalog.getPackage(id); }

    @PutMapping("/packages/{id}")
    @Operation(summary = "Update a package's price, description, service interval or duration (admin)")
    public PackageResponse update(@PathVariable @Min(1) long id, @Valid @RequestBody PackageUpdateRequest request) {
        return catalog.updatePackage(id, request);
    }

    @GetMapping("/packages/{id}/items")
    @Operation(summary = "Everything the package covers (includes the lower packages' items)")
    public List<ServiceItemResponse> items(@PathVariable @Min(1) long id) { return catalog.packageItems(id); }

    @GetMapping("/service-items")
    @Operation(summary = "List all service items; optionally only those introduced by one tier")
    public List<ServiceItemResponse> allItems(@RequestParam(required = false) PackageTier tier) {
        return catalog.listItems(tier);
    }

    @PostMapping("/service-items")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a service item to a tier (admin)")
    public ServiceItemResponse createItem(@Valid @RequestBody ServiceItemRequest request) {
        return catalog.createItem(request);
    }

    @PutMapping("/service-items/{id}")
    @Operation(summary = "Edit or retire (active=false) a service item (admin)")
    public ServiceItemResponse updateItem(@PathVariable @Min(1) long id, @Valid @RequestBody ServiceItemRequest request) {
        return catalog.updateItem(id, request);
    }
}
