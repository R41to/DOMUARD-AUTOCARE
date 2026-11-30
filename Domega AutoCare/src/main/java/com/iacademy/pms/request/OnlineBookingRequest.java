package com.iacademy.pms.request;

import java.time.LocalDateTime;
import com.iacademy.pms.entity.FuelType;
import com.iacademy.pms.entity.TransmissionType;
import jakarta.validation.constraints.*;

/** What a customer fills in on the public website's "Book a slot" form. */
public record OnlineBookingRequest(
        @NotBlank(message = "First name is mandatory") @Size(max = 50) String firstName,
        @NotBlank(message = "Last name is mandatory") @Size(max = 50) String lastName,
        @NotBlank(message = "Mobile number is mandatory")
        @Pattern(regexp = "^[0-9+()\\- ]{7,20}$", message = "Mobile number must be 7-20 digits") String phone,
        @Email(message = "Invalid email format") @Size(max = 100) String email,
        @NotBlank(message = "Plate number is mandatory") @Size(max = 15) String plateNumber,
        @NotBlank(message = "Make is mandatory") @Size(max = 50) String make,
        @NotBlank(message = "Model is mandatory") @Size(max = 50) String model,
        @NotNull(message = "Year is mandatory") @Min(value = 1950, message = "Year must be 1950 or later") @Max(2100) Integer year,
        @NotNull(message = "Fuel type is mandatory") FuelType fuelType,
        @NotNull(message = "Transmission is mandatory") TransmissionType transmission,
        @Min(value = 0, message = "Odometer cannot be negative") Integer odometerKm,
        @NotNull(message = "Pick a package") @Min(1) Long packageId,
        @NotNull(message = "Pick a date and time") @Future(message = "Pick a date and time in the future") LocalDateTime scheduledAt,
        @Size(max = 500) String notes,
        /** Hidden "website" field: people never see it, spam bots fill it in. Must stay empty. */
        String website) {}
