package com.iacademy.pms.response;

import com.iacademy.pms.entity.FuelType;
import com.iacademy.pms.entity.TransmissionType;

public record VehicleResponse(Long id, Long customerId, String customerName, String plateNumber, String make,
                              String model, int year, String color, String vin, FuelType fuelType,
                              TransmissionType transmission, int odometerKm) {}
