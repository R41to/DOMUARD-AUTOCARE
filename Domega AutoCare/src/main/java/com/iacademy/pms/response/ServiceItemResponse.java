package com.iacademy.pms.response;

import com.iacademy.pms.entity.ItemCategory;
import com.iacademy.pms.entity.PackageTier;

public record ServiceItemResponse(Long id, String name, ItemCategory category, PackageTier tier,
                                  boolean conditional, boolean active, int sortOrder) {}
