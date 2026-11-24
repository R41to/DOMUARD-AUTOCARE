package com.iacademy.pms.request;

import jakarta.validation.constraints.Size;

public record CancelAppointmentRequest(@Size(max = 255) String reason) {}
