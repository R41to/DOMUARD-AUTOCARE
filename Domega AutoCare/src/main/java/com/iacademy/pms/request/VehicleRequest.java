package com.iacademy.pms.request;

import com.iacademy.pms.entity.FuelType;
import com.iacademy.pms.entity.TransmissionType;
import jakarta.validation.constraints.*;

public record VehicleRequest(
        @NotNull(message = "Customer is mandatory") @Min(1) Long customerId,
        @NotBlank(message = "Plate number is mandatory") @Size(max = 15) String plateNumber,
        @NotBlank(message = "Make is mandatory") @Size(max = 50) String make,
        @NotBlank(message = "Model is mandatory") @Size(max = 50) String model,
        @Min(value = 1950, message = "Year must be 1950 or later") @Max(value = 2100) int year,
        @Size(max = 30) String color,
        @Pattern(regexp = "^[A-HJ-NPR-Za-hj-npr-z0-9]{17}$", message = "VIN must be 17 characters (no I, O or Q)") String vin,
        @NotNull(message = "Fuel type is mandatory") FuelType fuelType,
        @NotNull(message = "Transmission is mandatory") TransmissionType transmission,
        @Min(value = 0, message = "Odometer cannot be negative") int odometerKm) {}
