package com.iacademy.pms.repository;

import java.util.List;
import com.iacademy.pms.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByAppointmentIdOrderByIdAsc(Long appointmentId);
}
