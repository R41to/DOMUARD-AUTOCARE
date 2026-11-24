package com.iacademy.pms.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import com.iacademy.pms.entity.*;
import com.iacademy.pms.repository.AppointmentRepository;
import com.iacademy.pms.repository.InspectionResultRepository;
import com.iacademy.pms.repository.MaintenanceProcedureRepository;
import com.iacademy.pms.repository.ServicePackageRepository;
import com.iacademy.pms.response.BillingSummary;
import com.iacademy.pms.response.PmsScheduleResponse;
import com.iacademy.pms.response.PmsScheduleResponse.DueStatus;
import com.iacademy.pms.response.PmsScheduleResponse.TierSchedule;
import com.iacademy.pms.response.VehicleHistoryEntry;
import com.iacademy.pms.util.Money;
import com.iacademy.pms.util.PmsMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A vehicle's completed-service history and its upcoming PMS schedule. */
@Service
public class VehicleHistoryService {
    private static final int DUE_SOON_DAYS = 30;
    private static final int DUE_SOON_KM = 500;

    private final VehicleService vehicles;
    private final AppointmentRepository appointments;
    private final InspectionResultRepository results;
    private final MaintenanceProcedureRepository procedures;
    private final ServicePackageRepository packages;
    private final BillingService billing;
    private final Clock clock;

    public VehicleHistoryService(VehicleService vehicles, AppointmentRepository appointments,
                                 InspectionResultRepository results, MaintenanceProcedureRepository procedures,
                                 ServicePackageRepository packages, BillingService billing, Clock clock) {
        this.vehicles = vehicles; this.appointments = appointments; this.results = results;
        this.procedures = procedures; this.packages = packages; this.billing = billing; this.clock = clock;
    }

    /** Completed services, newest first. */
    @Transactional(readOnly = true)
    public List<VehicleHistoryEntry> history(long vehicleId) {
        vehicles.require(vehicleId);
        List<VehicleHistoryEntry> entries = new ArrayList<>();
        for (Appointment a : appointments.findByVehicleIdAndStatusOrderByCompletedAtDesc(vehicleId, AppointmentStatus.COMPLETED)) {
            int good = 0, attention = 0, replacement = 0;
            List<String> findings = new ArrayList<>();
            for (InspectionResult r : results.findByAppointmentIdOrderByIdAsc(a.getId())) {
                switch (r.getStatus()) {
                    case GOOD -> good++;
                    case NEEDS_ATTENTION -> {
                        attention++;
                        findings.add(finding(r));
                    }
                    case NEEDS_REPLACEMENT -> {
                        replacement++;
                        findings.add(finding(r));
                    }
                    default -> { }
                }
            }
            List<String> done = procedures.findByAppointmentIdOrderByIdAsc(a.getId()).stream()
                    .map(MaintenanceProcedure::getDescription).toList();
            BillingSummary summary = billing.summarize(a);
            entries.add(new VehicleHistoryEntry(a.getId(), a.getCompletedAt(), a.getServicePackage().getTier(),
                    a.getServicePackage().getName(), a.getOdometerKm(),
                    a.getMechanic() == null ? null : a.getMechanic().getFullName(),
                    good, attention, replacement, findings, done, summary.total(), summary.paymentStatus()));
        }
        return entries;
    }

    /**
     * For each package, when it is next due. A higher package also counts as a lower one (a Full PMS
     * covers everything a Basic PMS does), so each tier is measured from the most recent service of
     * that tier or higher; before any such service it is measured from the vehicle's first PMS.
     */
    @Transactional(readOnly = true)
    public PmsScheduleResponse schedule(long vehicleId) {
        Vehicle vehicle = vehicles.require(vehicleId);
        LocalDateTime now = LocalDateTime.now(clock);
        List<Appointment> done = appointments.findByVehicleIdAndStatusOrderByCompletedAtDesc(vehicleId, AppointmentStatus.COMPLETED);
        List<TierSchedule> tiers = new ArrayList<>();

        for (ServicePackage p : packages.findAll().stream()
                .filter(ServicePackage::isActive)
                .sorted(Comparator.comparing((ServicePackage x) -> x.getTier().ordinal())).toList()) {
            Appointment baseline = done.stream()
                    .filter(a -> a.getServicePackage().getTier().ordinal() >= p.getTier().ordinal())
                    .findFirst()
                    .orElse(done.isEmpty() ? null : done.get(done.size() - 1));
            if (baseline == null) {
                tiers.add(new TierSchedule(p.getTier(), p.getName(), p.getIntervalKm(), p.getIntervalMonths(),
                        null, null, DueStatus.NEVER_SERVICED));
                continue;
            }
            LocalDateTime dueDate = baseline.getCompletedAt().plusMonths(p.getIntervalMonths());
            Integer baseKm = baseline.getOdometerKm();
            Integer dueKm = baseKm == null ? null : baseKm + p.getIntervalKm();
            DueStatus status = DueStatus.OK;
            boolean kmOverdue = dueKm != null && vehicle.getOdometerKm() >= dueKm;
            boolean kmSoon = dueKm != null && vehicle.getOdometerKm() + DUE_SOON_KM >= dueKm;
            if (!now.isBefore(dueDate) || kmOverdue) status = DueStatus.OVERDUE;
            else if (!now.plusDays(DUE_SOON_DAYS).isBefore(dueDate) || kmSoon) status = DueStatus.DUE_SOON;
            tiers.add(new TierSchedule(p.getTier(), p.getName(), p.getIntervalKm(), p.getIntervalMonths(),
                    dueDate, dueKm, status));
        }

        PackageTier recommended = highest(tiers, DueStatus.OVERDUE);
        if (recommended == null) recommended = done.isEmpty() ? PackageTier.BASIC : highest(tiers, DueStatus.DUE_SOON);

        List<AppointmentStatus> open = List.of(AppointmentStatus.SCHEDULED, AppointmentStatus.IN_PROGRESS);
        var upcoming = appointments.findByVehicleIdAndStatusInOrderByScheduledAtAsc(vehicleId, open).stream()
                .map(a -> PmsMapper.appointment(a, null)).toList();
        Appointment last = done.isEmpty() ? null : done.get(0);
        return new PmsScheduleResponse(vehicle.getId(), vehicle.getPlateNumber(), vehicle.getOdometerKm(),
                last == null ? null : last.getCompletedAt(), last == null ? null : last.getOdometerKm(),
                recommended, tiers, upcoming);
    }

    private PackageTier highest(List<TierSchedule> tiers, DueStatus status) {
        PackageTier best = null;
        for (TierSchedule t : tiers)
            if (t.status() == status && (best == null || t.tier().ordinal() > best.ordinal())) best = t.tier();
        return best;
    }

    private String finding(InspectionResult r) {
        String text = r.getItemName() + " - " + r.getStatus();
        return r.getRemarks() == null ? text : text + ": " + r.getRemarks();
    }
}
