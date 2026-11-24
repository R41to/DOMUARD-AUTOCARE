package com.iacademy.pms.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProcedureResponse(Long id, Long serviceItemId, String serviceItemName, String description,
                                BigDecimal additionalCost, String recordedBy, LocalDateTime recordedAt) {}
