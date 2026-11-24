package com.iacademy.pms.response;

import com.iacademy.pms.entity.InspectionStatus;
import com.iacademy.pms.entity.ItemCategory;

public record InspectionResponse(Long id, Long serviceItemId, String itemName, ItemCategory category,
                                 boolean conditional, InspectionStatus status, String remarks) {}
