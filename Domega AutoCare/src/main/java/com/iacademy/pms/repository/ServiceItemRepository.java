package com.iacademy.pms.repository;

import java.util.Collection;
import java.util.List;
import com.iacademy.pms.entity.PackageTier;
import com.iacademy.pms.entity.ServiceItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceItemRepository extends JpaRepository<ServiceItem, Long> {
    List<ServiceItem> findByActiveTrueAndTierIn(Collection<PackageTier> tiers);
}
