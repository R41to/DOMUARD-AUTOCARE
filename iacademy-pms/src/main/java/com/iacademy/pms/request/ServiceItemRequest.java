package com.iacademy.pms.request;

import com.iacademy.pms.entity.ItemCategory;
import com.iacademy.pms.entity.PackageTier;
import jakarta.validation.constraints.*;

public record ServiceItemRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull ItemCategory category,
        @NotNull(message = "Tier is the lowest package that includes this item") PackageTier tier,
        boolean conditional,
        boolean active,
        int sortOrder) {}
