package com.fintra.dto.category;

import com.fintra.entity.Category;
import com.fintra.entity.CategoryType;
import java.time.Instant;

public record CategoryResponse(
        Long id,
        String name,
        CategoryType type,
        Instant createdAt
) {
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getType(),
                category.getCreatedAt()
        );
    }
}
