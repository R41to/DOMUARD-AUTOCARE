package com.iacademy.pms.service;

import java.util.List;
import com.iacademy.pms.entity.Appointment;
import com.iacademy.pms.entity.AppointmentStatus;
import com.iacademy.pms.entity.InspectionResult;
import com.iacademy.pms.entity.InspectionStatus;
import com.iacademy.pms.repository.InspectionResultRepository;
import com.iacademy.pms.request.InspectionBulkRequest;
import com.iacademy.pms.request.InspectionUpdateRequest;
import com.iacademy.pms.response.InspectionResponse;
import com.iacademy.pms.util.Errors;
import com.iacademy.pms.util.PmsMapper;
import com.iacademy.pms.util.Text;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The inspection checklist: each component is Good, Needs attention, Needs replacement (or Not applicable). */
@Service
public class InspectionService {
    private final InspectionResultRepository results;
    private final AppointmentService appointments;

    public InspectionService(InspectionResultRepository results, AppointmentService appointments) {
        this.results = results; this.appointments = appointments;
    }

    @Transactional(readOnly = true)
    public List<InspectionResponse> list(long appointmentId) {
        appointments.require(appointmentId);
        return results.findByAppointmentIdOrderByIdAsc(appointmentId).stream().map(PmsMapper::inspection).toList();
    }

    @Transactional
    public InspectionResponse update(long appointmentId, long resultId, InspectionUpdateRequest r) {
        requireInProgress(appointments.require(appointmentId));
        InspectionResult row = apply(appointmentId, resultId, r.status(), r.remarks());
        return PmsMapper.inspection(row);
    }

    @Transactional
    public List<InspectionResponse> updateMany(long appointmentId, InspectionBulkRequest request) {
        requireInProgress(appointments.require(appointmentId));
        for (InspectionBulkRequest.Entry e : request.results())
            apply(appointmentId, e.resultId(), e.status(), e.remarks());
        return results.findByAppointmentIdOrderByIdAsc(appointmentId).stream().map(PmsMapper::inspection).toList();
    }

    private InspectionResult apply(long appointmentId, long resultId, InspectionStatus status, String remarks) {
        if (status == InspectionStatus.PENDING)
            throw Errors.badRequest("Choose GOOD, NEEDS_ATTENTION, NEEDS_REPLACEMENT or NOT_APPLICABLE");
        InspectionResult row = results.findById(resultId)
                .filter(x -> x.getAppointment().getId().equals(appointmentId))
                .orElseThrow(() -> Errors.notFound("Checklist item"));
        row.setStatus(status);
        row.setRemarks(Text.trimToNull(remarks));
        return results.save(row);
    }

    private void requireInProgress(Appointment a) {
        if (a.getStatus() != AppointmentStatus.IN_PROGRESS)
            throw Errors.conflict("The checklist can only be edited while the service is in progress (current status: " + a.getStatus() + ")");
    }
}
