package com.iacademy.pms.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record MechanicRequest(
        @NotBlank @Size(max = 50) String firstName,
        @NotBlank @Size(max = 50) String lastName,
        @Pattern(regexp = "^[0-9+()\\- ]{7,20}$", message = "Phone must be 7-20 digits") String phone,
        Boolean active) {}
