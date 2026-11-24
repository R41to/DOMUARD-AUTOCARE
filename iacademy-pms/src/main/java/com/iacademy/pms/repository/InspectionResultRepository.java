package com.iacademy.pms.repository;

import java.util.List;
import com.iacademy.pms.entity.InspectionResult;
import com.iacademy.pms.entity.InspectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InspectionResultRepository extends JpaRepository<InspectionResult, Long> {
    List<InspectionResult> findByAppointmentIdOrderByIdAsc(Long appointmentId);
    long countByAppointmentIdAndStatus(Long appointmentId, InspectionStatus status);
    boolean existsByServiceItemId(Long serviceItemId);
}
