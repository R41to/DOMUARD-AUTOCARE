package com.iacademy.pms.repository;

import java.util.List;
import com.iacademy.pms.entity.Mechanic;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MechanicRepository extends JpaRepository<Mechanic, Long> {
    List<Mechanic> findAllByOrderByLastNameAscFirstNameAsc();
    List<Mechanic> findByActiveTrueOrderByLastNameAscFirstNameAsc();
}
