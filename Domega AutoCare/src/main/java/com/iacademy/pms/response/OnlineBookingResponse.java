package com.iacademy.pms.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Confirmation shown to the customer. Only echoes what they booked, never other stored data. */
public record OnlineBookingResponse(long reference, String packageName, LocalDateTime scheduledAt,
                                    BigDecimal quotedPrice, String plateNumber) {}
