package org.exemple.daretbe.dto.group;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateGroupRequest(
        @NotBlank(message = "Group name is required")
        @Size(max = 150, message = "Group name must not exceed 150 characters")
        String name,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description,

        @NotNull(message = "Monthly amount is required")
        @DecimalMin(value = "0.01", message = "Monthly amount must be greater than zero")
        @Digits(integer = 10, fraction = 2, message = "Monthly amount must have at most 10 integer digits and 2 decimals")
        BigDecimal monthlyAmount,

        @NotNull(message = "Max members is required")
        @Min(value = 2, message = "A Daret group must have at least 2 members")
        @Max(value = 100, message = "A Daret group cannot exceed 100 members")
        Integer maxMembers,

        LocalDate startDate) {}
