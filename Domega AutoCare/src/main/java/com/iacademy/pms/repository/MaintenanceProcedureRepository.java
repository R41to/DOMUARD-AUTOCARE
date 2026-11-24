package com.iacademy.pms.repository;

import java.util.List;
import com.iacademy.pms.entity.MaintenanceProcedure;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenanceProcedureRepository extends JpaRepository<MaintenanceProcedure, Long> {
    List<MaintenanceProcedure> findByAppointmentIdOrderByIdAsc(Long appointmentId);
}
