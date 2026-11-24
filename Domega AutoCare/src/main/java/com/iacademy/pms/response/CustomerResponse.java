package com.iacademy.pms.response;

import java.time.LocalDateTime;

public record CustomerResponse(Long id, String firstName, String lastName, String fullName, String email,
                               String phone, String address, LocalDateTime createdAt) {}
