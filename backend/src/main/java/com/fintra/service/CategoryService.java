package com.fintra.service;

import com.fintra.dto.category.CategoryRequest;
import com.fintra.dto.category.CategoryResponse;
import com.fintra.entity.Category;
import com.fintra.entity.CategoryType;
import com.fintra.entity.User;
import com.fintra.exception.ConflictException;
import com.fintra.exception.ResourceNotFoundException;
import com.fintra.repository.CategoryRepository;
import com.fintra.repository.TransactionRepository;
import com.fintra.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages income and expense categories owned by the authenticated user.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public CategoryService(
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            UserRepository userRepository
    ) {
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories(Long userId, CategoryType type) {
        List<Category> categories = type == null
                ? categoryRepository.findByUserIdOrderByTypeAscNameAsc(userId)
                : categoryRepository.findByUserIdAndTypeOrderByNameAsc(userId, type);
        return categories.stream().map(CategoryResponse::from).toList();
    }

    @Transactional
    public CategoryResponse createCategory(Long userId, CategoryRequest request) {
        String trimmedName = request.name().trim();
        if (categoryRepository.existsByUserIdAndNameIgnoreCaseAndType(userId, trimmedName, request.type())) {
            throw new ConflictException("Category already exists for this type");
        }

        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        Category created = categoryRepository.save(new Category(owner, trimmedName, request.type()));
        return CategoryResponse.from(created);
    }

    @Transactional
    public CategoryResponse updateCategory(Long userId, Long categoryId, CategoryRequest request) {
        Category category = findOwnedCategory(userId, categoryId);
        String trimmedName = request.name().trim();

        boolean identityChanged = !category.getName().equalsIgnoreCase(trimmedName)
                || category.getType() != request.type();
        if (identityChanged
                && categoryRepository.existsByUserIdAndNameIgnoreCaseAndType(userId, trimmedName, request.type())) {
            throw new ConflictException("Category already exists for this type");
        }

        category.setName(trimmedName);
        category.setType(request.type());
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(Long userId, Long categoryId) {
        Category category = findOwnedCategory(userId, categoryId);
        if (transactionRepository.existsByCategoryId(categoryId)) {
            throw new ConflictException("Cannot delete a category that is used by existing transactions");
        }
        categoryRepository.delete(category);
    }

    private Category findOwnedCategory(Long userId, Long categoryId) {
        return categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
    }
}
