package com.iacademy.pms.response;

public record MechanicResponse(Long id, String firstName, String lastName, String fullName, String phone,
                               boolean active) {}
