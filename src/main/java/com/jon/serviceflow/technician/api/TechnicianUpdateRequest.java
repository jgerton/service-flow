package com.jon.serviceflow.technician.api;

import com.jon.serviceflow.common.api.validation.PhoneNumber;
import com.jon.serviceflow.technician.domain.TechnicianSkill;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record TechnicianUpdateRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @PhoneNumber String phone,
        @NotEmpty Set<@NotNull TechnicianSkill> skills,
        @NotNull @PositiveOrZero Long version) {

    public TechnicianUpdateRequest {
        firstName = trim(firstName);
        lastName = trim(lastName);
        email = trim(email);
        phone = trim(phone);
        skills = skills == null ? null : Set.copyOf(skills);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
