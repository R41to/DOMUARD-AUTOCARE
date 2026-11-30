package com.iacademy.pms.repository;

import java.util.List;
import com.iacademy.pms.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    List<Vehicle> findAllByOrderByPlateNumberAsc();
    List<Vehicle> findByCustomerIdOrderByPlateNumberAsc(Long customerId);
    boolean existsByCustomerId(Long customerId);
    boolean existsByPlateNumber(String plateNumber);
    java.util.Optional<Vehicle> findByPlateNumber(String plateNumber);
    boolean existsByPlateNumberAndIdNot(String plateNumber, Long id);
    boolean existsByVin(String vin);
    boolean existsByVinAndIdNot(String vin, Long id);

    /** {@code pattern} must already be lower-cased and wrapped in % wildcards. */
    @Query("""
            select v from Vehicle v
            where lower(v.plateNumber) like :pattern or lower(v.make) like :pattern
               or lower(v.model) like :pattern or lower(v.vin) like :pattern
            order by v.plateNumber""")
    List<Vehicle> search(@Param("pattern") String pattern);
}
