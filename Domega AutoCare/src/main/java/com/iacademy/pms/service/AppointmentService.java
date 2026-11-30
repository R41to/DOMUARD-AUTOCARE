package com.iacademy.pms.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import com.iacademy.pms.entity.*;
import com.iacademy.pms.repository.AppointmentRepository;
import com.iacademy.pms.repository.InspectionResultRepository;
import com.iacademy.pms.request.*;
import com.iacademy.pms.response.AppointmentResponse;
import com.iacademy.pms.util.Errors;
import com.iacademy.pms.util.FindAuthenticatedUser;
import com.iacademy.pms.util.Money;
import com.iacademy.pms.util.PmsMapper;
import com.iacademy.pms.util.Text;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Appointment lifecycle: SCHEDULED -> IN_PROGRESS -> COMPLETED (or CANCELLED from either open state).
 * Starting an appointment generates the inspection checklist from the booked package.
 */
@Service
public class AppointmentService {
    private static final List<AppointmentStatus> OPEN = List.of(AppointmentStatus.SCHEDULED, AppointmentStatus.IN_PROGRESS);
    private static final int WALK_IN_GRACE_MINUTES = 15;

    private final AppointmentRepository appointments;
    private final InspectionResultRepository results;
    private final VehicleService vehicles;
    private final MechanicService mechanics;
    private final CatalogService catalog;
    private final BillingService billing;
    private final FindAuthenticatedUser currentUser;
    private final Clock clock;

    public AppointmentService(AppointmentRepository appointments, InspectionResultRepository results,
                              VehicleService vehicles, MechanicService mechanics, CatalogService catalog,
                              BillingService billing, FindAuthenticatedUser currentUser, Clock clock) {
        this.appointments = appointments; this.results = results; this.vehicles = vehicles;
        this.mechanics = mechanics; this.catalog = catalog; this.billing = billing;
        this.currentUser = currentUser; this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> list(AppointmentStatus status, LocalDate from, LocalDate to,
                                          Long vehicleId, Long mechanicId) {
        LocalDateTime start = from == null ? LocalDateTime.of(2000, 1, 1, 0, 0) : from.atStartOfDay();
        LocalDateTime end = to == null ? LocalDateTime.of(2999, 1, 1, 0, 0) : to.plusDays(1).atStartOfDay();
        return appointments.findScheduledBetween(start, end).stream()
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> vehicleId == null || a.getVehicle().getId().equals(vehicleId))
                .filter(a -> mechanicId == null || (a.getMechanic() != null && a.getMechanic().getId().equals(mechanicId)))
                .map(a -> PmsMapper.appointment(a, null)).toList();
    }

    @Transactional(readOnly = true)
    public AppointmentResponse get(long id) { return detail(require(id)); }

    @Transactional
    public AppointmentResponse create(AppointmentRequest r) {
        return create(r, currentUser.getAuthenticatedUser().getUsername());
    }

    /** Booked by a customer on the public website: no signed-in user, so it is marked as "website". */
    @Transactional
    public AppointmentResponse createOnline(AppointmentRequest r) {
        return create(r, ONLINE_BOOKING);
    }

    public static final String ONLINE_BOOKING = "website";

    private AppointmentResponse create(AppointmentRequest r, String createdBy) {
        Vehicle vehicle = vehicles.require(r.vehicleId());
        ServicePackage pkg = requireActivePackage(r.packageId());
        Mechanic mechanic = r.mechanicId() == null ? null : requireActiveMechanic(r.mechanicId());
        requireNotInPast(r.scheduledAt());
        checkAvailability(vehicle.getId(), mechanic, r.scheduledAt(), pkg.getDurationMinutes(), null);

        Appointment a = new Appointment();
        a.setVehicle(vehicle);
        a.setServicePackage(pkg);
        a.setMechanic(mechanic);
        a.setScheduledAt(r.scheduledAt());
        a.setStatus(AppointmentStatus.SCHEDULED);
        a.setQuotedPrice(Money.of(pkg.getPrice())); // price is locked in at booking
        a.setNotes(Text.trimToNull(r.notes()));
        a.setCreatedBy(createdBy);
        return detail(appointments.save(a));
    }

    /** Reschedule, change package or edit notes. Only while still SCHEDULED. */
    @Transactional
    public AppointmentResponse update(long id, AppointmentUpdateRequest r) {
        Appointment a = require(id);
        requireStatus(a, AppointmentStatus.SCHEDULED, "Only scheduled appointments can be edited");
        ServicePackage pkg = a.getServicePackage();
        if (!pkg.getId().equals(r.packageId())) {
            pkg = requireActivePackage(r.packageId());
            a.setServicePackage(pkg);
            a.setQuotedPrice(Money.of(pkg.getPrice()));
        }
        if (!a.getScheduledAt().equals(r.scheduledAt())) requireNotInPast(r.scheduledAt());
        checkAvailability(a.getVehicle().getId(), a.getMechanic(), r.scheduledAt(), pkg.getDurationMinutes(), a.getId());
        a.setScheduledAt(r.scheduledAt());
        a.setNotes(Text.trimToNull(r.notes()));
        return detail(appointments.save(a));
    }

    @Transactional
    public AppointmentResponse assignMechanic(long id, AssignMechanicRequest r) {
        Appointment a = require(id);
        if (!a.getStatus().isOpen()) throw Errors.conflict("Cannot assign a mechanic to a " + a.getStatus() + " appointment");
        Mechanic mechanic = requireActiveMechanic(r.mechanicId());
        checkAvailability(a.getVehicle().getId(), mechanic, a.getScheduledAt(),
                a.getServicePackage().getDurationMinutes(), a.getId());
        a.setMechanic(mechanic);
        return detail(appointments.save(a));
    }

    /** Check-in: records the odometer and creates one PENDING checklist row per item in the package. */
    @Transactional
    public AppointmentResponse start(long id, StartAppointmentRequest r) {
        Appointment a = require(id);
        requireStatus(a, AppointmentStatus.SCHEDULED, "Only scheduled appointments can be started");
        if (a.getMechanic() == null) throw Errors.conflict("Assign a mechanic before starting the service");
        Vehicle vehicle = a.getVehicle();
        if (r.odometerKm() < vehicle.getOdometerKm())
            throw Errors.badRequest("Odometer cannot be lower than the last reading (" + vehicle.getOdometerKm() + " km)");

        for (ServiceItem item : catalog.itemsFor(a.getServicePackage().getTier())) {
            InspectionResult row = new InspectionResult();
            row.setAppointment(a);
            row.setServiceItem(item);
            row.setItemName(item.getName());
            row.setCategory(item.getCategory());
            row.setConditional(item.isConditional());
            row.setStatus(InspectionStatus.PENDING);
            results.save(row);
        }
        vehicle.setOdometerKm(r.odometerKm());
        a.setOdometerKm(r.odometerKm());
        a.setStartedAt(LocalDateTime.now(clock));
        a.setStatus(AppointmentStatus.IN_PROGRESS);
        return detail(appointments.save(a));
    }

    @Transactional
    public AppointmentResponse complete(long id) {
        Appointment a = require(id);
        requireStatus(a, AppointmentStatus.IN_PROGRESS, "Only in-progress appointments can be completed");
        long pending = results.countByAppointmentIdAndStatus(id, InspectionStatus.PENDING);
        if (pending > 0)
            throw Errors.conflict(pending + " checklist item(s) are still pending. Mark each Good, Needs attention, Needs replacement or Not applicable.");
        a.setCompletedAt(LocalDateTime.now(clock));
        a.setStatus(AppointmentStatus.COMPLETED);
        return detail(appointments.save(a));
    }

    @Transactional
    public AppointmentResponse cancel(long id, CancelAppointmentRequest r) {
        Appointment a = require(id);
        if (!a.getStatus().isOpen()) throw Errors.conflict("Only scheduled or in-progress appointments can be cancelled");
        a.setStatus(AppointmentStatus.CANCELLED);
        a.setCancelReason(r == null ? null : Text.trimToNull(r.reason()));
        return detail(appointments.save(a));
    }

    public Appointment require(long id) {
        return appointments.findById(id).orElseThrow(() -> Errors.notFound("Appointment"));
    }

    // ----- helpers -----
    private AppointmentResponse detail(Appointment a) {
        return PmsMapper.appointment(a, billing.summarize(a));
    }

    private void requireStatus(Appointment a, AppointmentStatus expected, String message) {
        if (a.getStatus() != expected) throw Errors.conflict(message + " (current status: " + a.getStatus() + ")");
    }

    private ServicePackage requireActivePackage(long id) {
        ServicePackage p = catalog.requirePackage(id);
        if (!p.isActive()) throw Errors.badRequest("The " + p.getName() + " package is not currently offered");
        return p;
    }

    private Mechanic requireActiveMechanic(long id) {
        Mechanic m = mechanics.require(id);
        if (!m.isActive()) throw Errors.badRequest(m.getFullName() + " is not active");
        return m;
    }

    private void requireNotInPast(LocalDateTime when) {
        if (when.isBefore(LocalDateTime.now(clock).minusMinutes(WALK_IN_GRACE_MINUTES)))
            throw Errors.badRequest("Appointments cannot be scheduled in the past");
    }

    /** A vehicle or mechanic cannot be in two open appointments whose time windows overlap. */
    private void checkAvailability(Long vehicleId, Mechanic mechanic, LocalDateTime start, int minutes, Long ignoreId) {
        LocalDateTime end = start.plusMinutes(minutes);
        for (Appointment other : appointments.findByVehicleIdAndStatusIn(vehicleId, OPEN))
            if (overlaps(other, start, end, ignoreId))
                throw Errors.conflict("This vehicle already has an appointment that overlaps that time");
        if (mechanic != null)
            for (Appointment other : appointments.findByMechanicIdAndStatusIn(mechanic.getId(), OPEN))
                if (overlaps(other, start, end, ignoreId))
                    throw Errors.conflict(mechanic.getFullName() + " is already booked at that time");
    }

    private boolean overlaps(Appointment other, LocalDateTime start, LocalDateTime end, Long ignoreId) {
        if (Objects.equals(other.getId(), ignoreId)) return false;
        LocalDateTime otherEnd = other.getScheduledAt().plusMinutes(other.getServicePackage().getDurationMinutes());
        return other.getScheduledAt().isBefore(end) && otherEnd.isAfter(start);
    }
}
