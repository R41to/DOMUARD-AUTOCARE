package com.iacademy.pms.controller;

import java.util.List;
import com.iacademy.pms.response.PackageResponse;
import com.iacademy.pms.response.SiteInfoResponse;
import com.iacademy.pms.service.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only data for the public website (no login). Nothing here exposes customer data:
 * only the active packages and the shop's own contact details.
 * Staff/admin package management stays under /api/packages.
 */
@SecurityRequirements
@RestController
@RequestMapping("/api/public")
@Tag(name = "0. Public website", description = "Read-only data the home page loads without logging in")
public class PublicController {

    private final CatalogService catalog;
    private final SiteInfoResponse siteInfo;

    public PublicController(CatalogService catalog,
                            @Value("${app.shop.name}") String name,
                            @Value("${app.shop.address}") String address,
                            @Value("${app.shop.hours}") String hours,
                            @Value("${app.shop.phone}") String phone) {
        this.catalog = catalog;
        this.siteInfo = new SiteInfoResponse(name, address, hours, phone);
    }

    @GetMapping("/packages")
    @Operation(summary = "Active PMS packages with prices, for the home page")
    public List<PackageResponse> packages() {
        return catalog.listPackages().stream().filter(PackageResponse::active).toList();
    }

    @GetMapping("/site-info")
    @Operation(summary = "Shop name, address, hours and phone")
    public SiteInfoResponse siteInfo() {
        return siteInfo;
    }
}
