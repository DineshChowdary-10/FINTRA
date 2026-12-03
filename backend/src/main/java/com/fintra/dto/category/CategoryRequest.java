package com.fintra.dto.category;

import com.fintra.entity.CategoryType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "Category name is required")
        @Size(min = 2, max = 80, message = "Category name must be between 2 and 80 characters")
        String name,

        @NotNull(message = "Category type is required")
        CategoryType type
) {
}
