package com.iacademy.pms.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.iacademy.pms.entity.AppointmentStatus;
import com.iacademy.pms.entity.PackageTier;

/** {@code billing} is only filled in for single-appointment lookups. */
public record AppointmentResponse(Long id, Long vehicleId, String plateNumber, String vehicle,
                                  Long customerId, String customerName,
                                  Long packageId, PackageTier packageTier, String packageName,
                                  Long mechanicId, String mechanicName,
                                  LocalDateTime scheduledAt, LocalDateTime startedAt, LocalDateTime completedAt,
                                  AppointmentStatus status, BigDecimal quotedPrice, Integer odometerKm,
                                  String notes, String cancelReason, String createdBy, BillingSummary billing) {}
