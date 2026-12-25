package com.tap.service.impl;

import com.tap.domain.UserRole;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.mapper.CategoryMapper;
import com.tap.modal.Category;
import com.tap.modal.Store;
import com.tap.modal.User;
import com.tap.payload.dto.CategoryDTO;
import com.tap.repository.CategoryRepository;
import com.tap.repository.StoreRepository;
import com.tap.service.CategoryService;
import com.tap.service.TenantAccessService;
import com.tap.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserService userService;
    private final StoreRepository storeRepository;
    private final TenantAccessService tenantAccessService;

    @Override
    public CategoryDTO createCategory(CategoryDTO dto) throws Exception {
        User user = userService.getCurrentUser();
        Store store = storeRepository.findById(dto.getStoreId())
                .orElseThrow(() -> new ResourceNotFoundException("Store not found"));

        checkAuthority(user, store);

        Category category = Category.builder()
                .store(store)
                .name(dto.getName())
                .build();

        return CategoryMapper.toDto(categoryRepository.save(category));
    }

    @Override
    public List<CategoryDTO> getCategoriesByStore(Long storeId) {
        tenantAccessService.assertSameStore(storeId);
        List<Category> categories = categoryRepository.findByStoreId(storeId);
        return categories.stream()
                .map(CategoryMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public CategoryDTO updateCategory(Long categoryId, CategoryDTO dto) throws Exception {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not exists"));

        User user = userService.getCurrentUser();
        checkAuthority(user, category.getStore());

        category.setName(dto.getName());
        return CategoryMapper.toDto(categoryRepository.save(category));
    }

    @Override
    public void deleteCategory(Long id) throws Exception {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not exists"));

        User user = userService.getCurrentUser();
        checkAuthority(user, category.getStore());

        categoryRepository.delete(category);
    }

    private void checkAuthority(User user, Store store) {
        if (tenantAccessService.isPlatformAdmin(user)) {
            return;
        }
        boolean isAdmin = user.getRole() == UserRole.ROLE_STORE_ADMIN;
        boolean isManager = user.getRole() == UserRole.ROLE_STORE_MANAGER;
        Store userStore = tenantAccessService.resolveUserStore(user);
        boolean isSameStore = store != null && userStore != null && store.getId().equals(userStore.getId());

        if (!((isAdmin || isManager) && isSameStore)) {
            throw new AccessDeniedException("You don't have permission to manage this category");
        }
    }
}
