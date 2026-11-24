package com.iacademy.pms.service;

import java.util.Comparator;
import java.util.List;
import com.iacademy.pms.entity.PackageTier;
import com.iacademy.pms.entity.ServiceItem;
import com.iacademy.pms.entity.ServicePackage;
import com.iacademy.pms.repository.ServiceItemRepository;
import com.iacademy.pms.repository.ServicePackageRepository;
import com.iacademy.pms.request.PackageUpdateRequest;
import com.iacademy.pms.request.ServiceItemRequest;
import com.iacademy.pms.response.PackageResponse;
import com.iacademy.pms.response.ServiceItemResponse;
import com.iacademy.pms.util.Errors;
import com.iacademy.pms.util.Money;
import com.iacademy.pms.util.PmsMapper;
import com.iacademy.pms.util.Text;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The three PMS packages, their prices, and the service items each one includes. */
@Service
public class CatalogService {
    private static final Comparator<ServiceItem> ITEM_ORDER = Comparator
            .comparing((ServiceItem i) -> i.getTier().ordinal())
            .thenComparingInt(ServiceItem::getSortOrder)
            .thenComparing(ServiceItem::getId);

    private final ServicePackageRepository packages;
    private final ServiceItemRepository items;

    public CatalogService(ServicePackageRepository packages, ServiceItemRepository items) {
        this.packages = packages; this.items = items;
    }

    // ----- packages -----
    @Transactional(readOnly = true)
    public List<PackageResponse> listPackages() {
        return packages.findAll().stream()
                .sorted(Comparator.comparing((ServicePackage p) -> p.getTier().ordinal()))
                .map(p -> PmsMapper.servicePackage(p, itemsFor(p.getTier()).size())).toList();
    }

    @Transactional(readOnly = true)
    public PackageResponse getPackage(long id) {
        ServicePackage p = requirePackage(id);
        return PmsMapper.servicePackage(p, itemsFor(p.getTier()).size());
    }

    @Transactional
    public PackageResponse updatePackage(long id, PackageUpdateRequest r) {
        ServicePackage p = requirePackage(id);
        p.setName(r.name().trim());
        p.setDescription(Text.trimToNull(r.description()));
        p.setPrice(Money.of(r.price()));
        p.setIntervalKm(r.intervalKm());
        p.setIntervalMonths(r.intervalMonths());
        p.setDurationMinutes(r.durationMinutes());
        p.setActive(r.active());
        p = packages.save(p);
        return PmsMapper.servicePackage(p, itemsFor(p.getTier()).size());
    }

    /** Everything a package covers: its own items plus all lower tiers' items. */
    @Transactional(readOnly = true)
    public List<ServiceItemResponse> packageItems(long id) {
        return itemsFor(requirePackage(id).getTier()).stream().map(PmsMapper::serviceItem).toList();
    }

    public List<ServiceItem> itemsFor(PackageTier tier) {
        return items.findByActiveTrueAndTierIn(tier.included()).stream().sorted(ITEM_ORDER).toList();
    }

    public ServicePackage requirePackage(long id) {
        return packages.findById(id).orElseThrow(() -> Errors.notFound("Package"));
    }

    // ----- service items -----
    @Transactional(readOnly = true)
    public List<ServiceItemResponse> listItems(PackageTier tier) {
        return items.findAll().stream()
                .filter(i -> tier == null || i.getTier() == tier)
                .sorted(ITEM_ORDER).map(PmsMapper::serviceItem).toList();
    }

    @Transactional
    public ServiceItemResponse createItem(ServiceItemRequest r) {
        ServiceItem i = new ServiceItem();
        applyItem(i, r);
        return PmsMapper.serviceItem(items.save(i));
    }

    @Transactional
    public ServiceItemResponse updateItem(long id, ServiceItemRequest r) {
        ServiceItem i = items.findById(id).orElseThrow(() -> Errors.notFound("Service item"));
        applyItem(i, r);
        return PmsMapper.serviceItem(items.save(i));
    }

    private void applyItem(ServiceItem i, ServiceItemRequest r) {
        i.setName(r.name().trim());
        i.setCategory(r.category());
        i.setTier(r.tier());
        i.setConditional(r.conditional());
        i.setActive(r.active());
        i.setSortOrder(r.sortOrder());
    }
}
