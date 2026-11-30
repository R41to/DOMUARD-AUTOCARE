package com.iacademy.pms.controller;

import java.util.List;
import com.iacademy.pms.config.BookingRateLimiter;
import com.iacademy.pms.request.OnlineBookingRequest;
import com.iacademy.pms.response.OnlineBookingResponse;
import com.iacademy.pms.response.PackageResponse;
import com.iacademy.pms.response.SiteInfoResponse;
import com.iacademy.pms.service.CatalogService;
import com.iacademy.pms.service.OnlineBookingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public website endpoints (no login): active packages, the shop's contact details, and online booking.
 * Nothing here returns stored customer data.
 * Staff/admin package management stays under /api/packages.
 */
@SecurityRequirements
@RestController
@RequestMapping("/api/public")
@Tag(name = "0. Public website", description = "What the home page uses without logging in")
public class PublicController {

    private final CatalogService catalog;
    private final OnlineBookingService bookings;
    private final BookingRateLimiter rateLimiter;
    private final SiteInfoResponse siteInfo;

    public PublicController(CatalogService catalog, OnlineBookingService bookings, BookingRateLimiter rateLimiter,
                            @Value("${app.shop.name}") String name,
                            @Value("${app.shop.address}") String address,
                            @Value("${app.shop.hours}") String hours,
                            @Value("${app.shop.phone}") String phone) {
        this.catalog = catalog;
        this.bookings = bookings;
        this.rateLimiter = rateLimiter;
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

    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Book a PMS from the website",
            description = "Finds the customer by mobile number (or registers them) and the car by plate (or registers it), "
                    + "then books an appointment marked as created by 'website'. Limited per visitor per hour.")
    public OnlineBookingResponse book(@Valid @RequestBody OnlineBookingRequest request, HttpServletRequest http) {
        rateLimiter.check(http.getRemoteAddr());
        return bookings.book(request);
    }
}
