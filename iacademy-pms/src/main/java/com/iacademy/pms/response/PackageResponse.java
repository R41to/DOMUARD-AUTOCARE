package com.iacademy.pms.response;

import java.math.BigDecimal;
import com.iacademy.pms.entity.PackageTier;

public record PackageResponse(Long id, PackageTier tier, String name, String description, BigDecimal price,
                              int intervalKm, int intervalMonths, int durationMinutes, boolean active,
                              int itemCount) {}
