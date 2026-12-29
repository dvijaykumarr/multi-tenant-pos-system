package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.payload.dto.CategoryDTO;
import com.tap.payload.response.ApiResponse;
import com.tap.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/categories")
@Tag(name = "Catalog - Categories", description = "Store-scoped product category management")
public class CategoryController {

    private final CategoryService categoryService;


    @PostMapping
    @PreAuthorize(AccessRules.STORE_LEVEL)  // createCategory
    @Operation(summary = "Create category -- Access: Store Owner / Store Manager")
    public ResponseEntity<CategoryDTO> createCategory(@Valid @RequestBody CategoryDTO categoryDTO) throws Exception {
        return ResponseEntity.ok(
                categoryService.createCategory(categoryDTO)
        );

    }


    @GetMapping("/store/{storeId}")
    @PreAuthorize(AccessRules.ALL_STAFF)    // getCategoriesByStoreId
    @Operation(summary = "List categories by store -- Access: All Store & Branch Staff")
    public ResponseEntity<List<CategoryDTO>> getCategoriesByStoreId(
            @PathVariable Long storeId) throws Exception {
        return ResponseEntity.ok(
                categoryService.getCategoriesByStore(storeId)
        );

    }

    @PutMapping("/{id}")
    @PreAuthorize(AccessRules.STORE_LEVEL)  // updateCategory
    @Operation(summary = "Update category -- Access: Store Owner / Store Manager")
    public ResponseEntity<CategoryDTO> updateCategory(
            @Valid @RequestBody CategoryDTO categoryDTO,
            @PathVariable Long id) throws Exception {
        return ResponseEntity.ok(
                categoryService.updateCategory(id, categoryDTO)
        );

    }


    @DeleteMapping("/{id}")
    @PreAuthorize(AccessRules.STORE_LEVEL)  // deleteCategory
    @Operation(summary = "Delete category -- Access: Store Owner / Store Manager")
    public ResponseEntity<ApiResponse> deleteCategory(
            @PathVariable Long id) throws Exception {

        categoryService.deleteCategory(id);
        ApiResponse apiResponse = new ApiResponse();
        apiResponse.setMessage("Category deleted successfully");

        return ResponseEntity.ok(apiResponse);

    }
















}
