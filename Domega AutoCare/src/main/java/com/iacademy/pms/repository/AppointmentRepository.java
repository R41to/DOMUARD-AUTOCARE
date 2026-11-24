package com.iacademy.pms.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import com.iacademy.pms.entity.Appointment;
import com.iacademy.pms.entity.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("""
            select a from Appointment a
            where a.scheduledAt >= :from and a.scheduledAt < :to
            order by a.scheduledAt asc, a.id asc""")
    List<Appointment> findScheduledBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<Appointment> findByMechanicIdAndStatusIn(Long mechanicId, Collection<AppointmentStatus> statuses);
    List<Appointment> findByVehicleIdAndStatusIn(Long vehicleId, Collection<AppointmentStatus> statuses);
    List<Appointment> findByVehicleIdAndStatusOrderByCompletedAtDesc(Long vehicleId, AppointmentStatus status);
    List<Appointment> findByVehicleIdAndStatusInOrderByScheduledAtAsc(Long vehicleId, Collection<AppointmentStatus> statuses);
    boolean existsByVehicleId(Long vehicleId);
    boolean existsByMechanicId(Long mechanicId);
    boolean existsByServicePackageId(Long packageId);
}
