package com.iacademy.pms.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CustomerRequest(
        @NotBlank(message = "First name is mandatory") @Size(max = 50) String firstName,
        @NotBlank(message = "Last name is mandatory") @Size(max = 50) String lastName,
        @Email(message = "Invalid email format") @Size(max = 100) String email,
        @NotBlank(message = "Phone is mandatory")
        @Pattern(regexp = "^[0-9+()\\- ]{7,20}$", message = "Phone must be 7-20 digits (+, -, spaces and brackets allowed)")
        String phone,
        @Size(max = 255) String address) {}
