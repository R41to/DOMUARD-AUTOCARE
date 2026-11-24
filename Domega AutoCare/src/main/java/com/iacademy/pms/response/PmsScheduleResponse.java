package com.iacademy.pms.response;

import java.time.LocalDateTime;
import java.util.List;
import com.iacademy.pms.entity.PackageTier;

public record PmsScheduleResponse(Long vehicleId, String plateNumber, int currentOdometerKm,
                                  LocalDateTime lastServiceAt, Integer lastServiceOdometerKm,
                                  PackageTier recommendedPackage, List<TierSchedule> tiers,
                                  List<AppointmentResponse> upcomingAppointments) {

    public enum DueStatus { NEVER_SERVICED, OK, DUE_SOON, OVERDUE }

    /** When a given package is next due, based on the last service that covered it. */
    public record TierSchedule(PackageTier tier, String packageName, int intervalKm, int intervalMonths,
                               LocalDateTime nextDueDate, Integer nextDueOdometerKm, DueStatus status) {}
}
