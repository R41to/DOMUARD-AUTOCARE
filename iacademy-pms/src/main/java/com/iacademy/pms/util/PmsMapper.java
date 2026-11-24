package com.iacademy.pms.util;

import com.iacademy.pms.entity.*;
import com.iacademy.pms.response.*;

/** Entity -> response conversion. Call inside a transaction (lazy associations are read here). */
public final class PmsMapper {
    private PmsMapper() {}

    public static CustomerResponse customer(Customer c) {
        return new CustomerResponse(c.getId(), c.getFirstName(), c.getLastName(), c.getFullName(), c.getEmail(),
                c.getPhone(), c.getAddress(), c.getCreatedAt());
    }

    public static VehicleResponse vehicle(Vehicle v) {
        Customer c = v.getCustomer();
        return new VehicleResponse(v.getId(), c.getId(), c.getFullName(), v.getPlateNumber(), v.getMake(),
                v.getModel(), v.getYear(), v.getColor(), v.getVin(), v.getFuelType(), v.getTransmission(),
                v.getOdometerKm());
    }

    public static PackageResponse servicePackage(ServicePackage p, int itemCount) {
        return new PackageResponse(p.getId(), p.getTier(), p.getName(), p.getDescription(), Money.of(p.getPrice()),
                p.getIntervalKm(), p.getIntervalMonths(), p.getDurationMinutes(), p.isActive(), itemCount);
    }

    public static ServiceItemResponse serviceItem(ServiceItem i) {
        return new ServiceItemResponse(i.getId(), i.getName(), i.getCategory(), i.getTier(), i.isConditional(),
                i.isActive(), i.getSortOrder());
    }

    public static MechanicResponse mechanic(Mechanic m) {
        return new MechanicResponse(m.getId(), m.getFirstName(), m.getLastName(), m.getFullName(), m.getPhone(),
                m.isActive());
    }

    public static AppointmentResponse appointment(Appointment a, BillingSummary billing) {
        Vehicle v = a.getVehicle();
        Customer c = v.getCustomer();
        ServicePackage p = a.getServicePackage();
        Mechanic m = a.getMechanic();
        return new AppointmentResponse(a.getId(), v.getId(), v.getPlateNumber(), v.getDescription(),
                c.getId(), c.getFullName(), p.getId(), p.getTier(), p.getName(),
                m == null ? null : m.getId(), m == null ? null : m.getFullName(),
                a.getScheduledAt(), a.getStartedAt(), a.getCompletedAt(), a.getStatus(), Money.of(a.getQuotedPrice()),
                a.getOdometerKm(), a.getNotes(), a.getCancelReason(), a.getCreatedBy(), billing);
    }

    public static InspectionResponse inspection(InspectionResult r) {
        return new InspectionResponse(r.getId(), r.getServiceItem().getId(), r.getItemName(), r.getCategory(),
                r.isConditional(), r.getStatus(), r.getRemarks());
    }

    public static ProcedureResponse procedure(MaintenanceProcedure p) {
        ServiceItem item = p.getServiceItem();
        return new ProcedureResponse(p.getId(), item == null ? null : item.getId(),
                item == null ? null : item.getName(), p.getDescription(), Money.of(p.getCost()), p.getRecordedBy(),
                p.getRecordedAt());
    }
}
