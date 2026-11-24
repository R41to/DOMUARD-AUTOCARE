package com.iacademy.pms.config;

import java.math.BigDecimal;
import com.iacademy.pms.entity.*;
import com.iacademy.pms.repository.ServiceItemRepository;
import com.iacademy.pms.repository.ServicePackageRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static com.iacademy.pms.entity.ItemCategory.*;
import static com.iacademy.pms.entity.PackageTier.*;

/**
 * Seeds the three PMS packages and their service items on first start (only when the tables are empty).
 * Prices and intervals are STARTING VALUES: an admin edits them through PUT /api/packages/{id}.
 */
@Configuration
public class CatalogSeeder {

    @Bean
    CommandLineRunner seedCatalog(ServicePackageRepository packages, ServiceItemRepository items) {
        return args -> {
            if (packages.count() == 0) {
                packages.save(pkg(BASIC, "Basic PMS", "Oil change and essential safety checks.", "1500.00", 5000, 6, 60));
                packages.save(pkg(STANDARD, "Standard PMS", "Everything in Basic plus filters, brakes, tire rotation, cooling system and a diagnostic scan.", "3500.00", 10000, 12, 120));
                packages.save(pkg(FULL, "Full PMS", "Everything in Standard plus fluids, ignition and fuel system service, alignment, balancing and chassis checks.", "8500.00", 20000, 24, 240));
            }
            if (items.count() == 0) seedItems(items);
        };
    }

    private void seedItems(ServiceItemRepository items) {
        int n = 0;
        // ---- BASIC ----
        items.save(item("Engine oil replacement", ENGINE, BASIC, false, ++n));
        items.save(item("Oil filter replacement", ENGINE, BASIC, false, ++n));
        items.save(item("Engine oil level inspection", ENGINE, BASIC, false, ++n));
        items.save(item("Coolant level inspection", COOLING, BASIC, false, ++n));
        items.save(item("Brake fluid level inspection", BRAKES, BASIC, false, ++n));
        items.save(item("Tire pressure checking", TIRES_AND_WHEELS, BASIC, false, ++n));
        items.save(item("Battery condition inspection", ELECTRICAL, BASIC, false, ++n));
        items.save(item("Brake pad inspection", BRAKES, BASIC, false, ++n));
        items.save(item("Headlight and signal light inspection", ELECTRICAL, BASIC, false, ++n));
        items.save(item("Windshield wiper inspection", GENERAL, BASIC, false, ++n));
        items.save(item("General visual inspection", GENERAL, BASIC, false, ++n));
        // ---- STANDARD (adds to Basic) ----
        items.save(item("Engine air filter cleaning or replacement", ENGINE, STANDARD, false, ++n));
        items.save(item("Cabin air filter inspection", AIR_CONDITIONING, STANDARD, false, ++n));
        items.save(item("Brake cleaning", BRAKES, STANDARD, false, ++n));
        items.save(item("Tire rotation", TIRES_AND_WHEELS, STANDARD, false, ++n));
        items.save(item("Battery voltage testing", ELECTRICAL, STANDARD, false, ++n));
        items.save(item("Radiator inspection", COOLING, STANDARD, false, ++n));
        items.save(item("Cooling system inspection", COOLING, STANDARD, false, ++n));
        items.save(item("Drive belt inspection", ENGINE, STANDARD, false, ++n));
        items.save(item("Hose inspection", ENGINE, STANDARD, false, ++n));
        items.save(item("Basic OBD-II diagnostic scanning", ELECTRICAL, STANDARD, false, ++n));
        items.save(item("Undercarriage visual inspection", GENERAL, STANDARD, false, ++n));
        // ---- FULL (adds to Standard). "if due" items are only replaced when the schedule/inspection calls for it. ----
        items.save(item("Transmission fluid inspection", TRANSMISSION, FULL, false, ++n));
        items.save(item("Transmission fluid replacement (if due)", TRANSMISSION, FULL, true, ++n));
        items.save(item("Brake fluid replacement (if due)", BRAKES, FULL, true, ++n));
        items.save(item("Coolant replacement (if due)", COOLING, FULL, true, ++n));
        items.save(item("Spark plug inspection", FUEL_AND_IGNITION, FULL, false, ++n));
        items.save(item("Spark plug replacement (if due)", FUEL_AND_IGNITION, FULL, true, ++n));
        items.save(item("Throttle body cleaning", FUEL_AND_IGNITION, FULL, false, ++n));
        items.save(item("Fuel injector cleaning", FUEL_AND_IGNITION, FULL, false, ++n));
        items.save(item("Wheel alignment", TIRES_AND_WHEELS, FULL, false, ++n));
        items.save(item("Wheel balancing", TIRES_AND_WHEELS, FULL, false, ++n));
        items.save(item("Suspension inspection", SUSPENSION_AND_STEERING, FULL, false, ++n));
        items.save(item("Steering system inspection", SUSPENSION_AND_STEERING, FULL, false, ++n));
        items.save(item("Air conditioning system inspection", AIR_CONDITIONING, FULL, false, ++n));
    }

    private ServicePackage pkg(PackageTier tier, String name, String description, String price,
                               int intervalKm, int intervalMonths, int durationMinutes) {
        ServicePackage p = new ServicePackage();
        p.setTier(tier); p.setName(name); p.setDescription(description); p.setPrice(new BigDecimal(price));
        p.setIntervalKm(intervalKm); p.setIntervalMonths(intervalMonths); p.setDurationMinutes(durationMinutes);
        p.setActive(true);
        return p;
    }

    private ServiceItem item(String name, ItemCategory category, PackageTier tier, boolean conditional, int order) {
        ServiceItem i = new ServiceItem();
        i.setName(name); i.setCategory(category); i.setTier(tier); i.setConditional(conditional);
        i.setActive(true); i.setSortOrder(order);
        return i;
    }
}
