package com.iacademy.pms.repository;

import java.util.Optional;
import com.iacademy.pms.entity.PackageTier;
import com.iacademy.pms.entity.ServicePackage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServicePackageRepository extends JpaRepository<ServicePackage, Long> {
    Optional<ServicePackage> findByTier(PackageTier tier);
}
