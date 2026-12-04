package ru.xorxrx.bankingapi.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "The name cannot be empty")
        @Size(max = 100)
        String fullName,

        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @NotBlank
        @Email
        @Size(max = 100)
        String email
) {
}
