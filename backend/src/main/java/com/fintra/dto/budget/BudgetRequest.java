package com.fintra.dto.budget;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

public record BudgetRequest(
        @NotNull(message = "Category is required")
        Long categoryId,

        @NotBlank(message = "Month is required")
        @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "Month must use YYYY-MM format")
        String monthYear,

        @NotNull(message = "Limit amount is required")
        @DecimalMin(value = "0.01", message = "Limit amount must be at least 0.01")
        @Digits(integer = 17, fraction = 2, message = "Limit amount must have up to 2 decimal places")
        BigDecimal limitAmount
) {
}
