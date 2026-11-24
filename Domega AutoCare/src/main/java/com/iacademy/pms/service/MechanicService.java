package com.iacademy.pms.service;

import java.util.List;
import com.iacademy.pms.entity.Mechanic;
import com.iacademy.pms.repository.AppointmentRepository;
import com.iacademy.pms.repository.MechanicRepository;
import com.iacademy.pms.request.MechanicRequest;
import com.iacademy.pms.response.MechanicResponse;
import com.iacademy.pms.util.Errors;
import com.iacademy.pms.util.PmsMapper;
import com.iacademy.pms.util.Text;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MechanicService {
    private final MechanicRepository mechanics;
    private final AppointmentRepository appointments;

    public MechanicService(MechanicRepository mechanics, AppointmentRepository appointments) {
        this.mechanics = mechanics; this.appointments = appointments;
    }

    @Transactional(readOnly = true)
    public List<MechanicResponse> list(boolean activeOnly) {
        var found = activeOnly ? mechanics.findByActiveTrueOrderByLastNameAscFirstNameAsc()
                : mechanics.findAllByOrderByLastNameAscFirstNameAsc();
        return found.stream().map(PmsMapper::mechanic).toList();
    }

    @Transactional(readOnly = true)
    public MechanicResponse get(long id) { return PmsMapper.mechanic(require(id)); }

    @Transactional
    public MechanicResponse create(MechanicRequest r) {
        Mechanic m = new Mechanic();
        apply(m, r);
        return PmsMapper.mechanic(mechanics.save(m));
    }

    @Transactional
    public MechanicResponse update(long id, MechanicRequest r) {
        Mechanic m = require(id);
        apply(m, r);
        return PmsMapper.mechanic(mechanics.save(m));
    }

    /** Mechanics with any appointment history can only be deactivated (PUT active=false), not deleted. */
    @Transactional
    public void delete(long id) {
        Mechanic m = require(id);
        if (appointments.existsByMechanicId(id))
            throw Errors.conflict("Mechanic has appointment history. Deactivate instead of deleting.");
        mechanics.delete(m);
    }

    public Mechanic require(long id) {
        return mechanics.findById(id).orElseThrow(() -> Errors.notFound("Mechanic"));
    }

    private void apply(Mechanic m, MechanicRequest r) {
        m.setFirstName(r.firstName().trim());
        m.setLastName(r.lastName().trim());
        m.setPhone(Text.trimToNull(r.phone()));
        m.setActive(r.active() == null || r.active());
    }
}
