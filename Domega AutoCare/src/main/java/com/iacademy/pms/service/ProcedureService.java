package com.iacademy.pms.service;

import java.util.List;
import com.iacademy.pms.entity.Appointment;
import com.iacademy.pms.entity.AppointmentStatus;
import com.iacademy.pms.entity.MaintenanceProcedure;
import com.iacademy.pms.entity.ServiceItem;
import com.iacademy.pms.repository.MaintenanceProcedureRepository;
import com.iacademy.pms.repository.ServiceItemRepository;
import com.iacademy.pms.request.ProcedureRequest;
import com.iacademy.pms.response.ProcedureResponse;
import com.iacademy.pms.util.Errors;
import com.iacademy.pms.util.FindAuthenticatedUser;
import com.iacademy.pms.util.Money;
import com.iacademy.pms.util.PmsMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What was actually done to the vehicle (and any extra charge such as parts beyond the package). */
@Service
public class ProcedureService {
    private final MaintenanceProcedureRepository procedures;
    private final ServiceItemRepository items;
    private final AppointmentService appointments;
    private final FindAuthenticatedUser currentUser;

    public ProcedureService(MaintenanceProcedureRepository procedures, ServiceItemRepository items,
                            AppointmentService appointments, FindAuthenticatedUser currentUser) {
        this.procedures = procedures; this.items = items; this.appointments = appointments; this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<ProcedureResponse> list(long appointmentId) {
        appointments.require(appointmentId);
        return procedures.findByAppointmentIdOrderByIdAsc(appointmentId).stream().map(PmsMapper::procedure).toList();
    }

    @Transactional
    public ProcedureResponse add(long appointmentId, ProcedureRequest r) {
        Appointment a = requireInProgress(appointments.require(appointmentId));
        ServiceItem item = r.serviceItemId() == null ? null
                : items.findById(r.serviceItemId()).orElseThrow(() -> Errors.notFound("Service item"));
        MaintenanceProcedure p = new MaintenanceProcedure();
        p.setAppointment(a);
        p.setServiceItem(item);
        p.setDescription(r.description().trim());
        p.setCost(Money.of(r.additionalCost()));
        p.setRecordedBy(currentUser.getAuthenticatedUser().getUsername());
        return PmsMapper.procedure(procedures.save(p));
    }

    @Transactional
    public void delete(long appointmentId, long procedureId) {
        requireInProgress(appointments.require(appointmentId));
        MaintenanceProcedure p = procedures.findById(procedureId)
                .filter(x -> x.getAppointment().getId().equals(appointmentId))
                .orElseThrow(() -> Errors.notFound("Procedure"));
        procedures.delete(p);
    }

    private Appointment requireInProgress(Appointment a) {
        if (a.getStatus() != AppointmentStatus.IN_PROGRESS)
            throw Errors.conflict("Procedures can only be recorded while the service is in progress (current status: " + a.getStatus() + ")");
        return a;
    }
}
