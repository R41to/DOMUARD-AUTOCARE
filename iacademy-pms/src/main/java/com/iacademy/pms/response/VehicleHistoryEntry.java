package com.iacademy.pms.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.iacademy.pms.entity.PackageTier;

public record VehicleHistoryEntry(Long appointmentId, LocalDateTime completedAt, PackageTier packageTier,
                                  String packageName, Integer odometerKm, String mechanicName,
                                  int goodCount, int needsAttentionCount, int needsReplacementCount,
                                  List<String> findings, List<String> proceduresPerformed,
                                  BigDecimal total, BillingSummary.PaymentStatus paymentStatus) {}
