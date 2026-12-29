package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.modal.Product;
import com.tap.modal.User;
import com.tap.payload.dto.ProductDTO;
import com.tap.payload.response.ApiResponse;
import com.tap.service.ProductService;
import com.tap.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/products")
@Tag(name = "Catalog - Products", description = "Store-scoped product catalog CRUD and keyword search")
public class ProductController {

    private final ProductService productService;
    private final UserService userService;



    @PostMapping ()
    @PreAuthorize(AccessRules.STORE_LEVEL)  // create
    @Operation(summary = "Create product -- Access: Store Owner / Store Manager")
    public ResponseEntity<ProductDTO> create(@Valid @RequestBody ProductDTO productDTO,
                                             @Parameter(hidden = true) @RequestHeader("Authorization") String jwt) throws Exception {

        User user = userService.getUserFromJwtToken(jwt);
        return ResponseEntity.ok(
                productService.createProduct(
                        productDTO, user

                )
        );

    }


    @GetMapping("/{id}")
    @PreAuthorize(AccessRules.ALL_STAFF)
    @Operation(summary = "Get product by ID -- Access: All Store & Branch Staff")
    public ResponseEntity<ProductDTO> getById(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @GetMapping("/store/{storeId}")
    @PreAuthorize(AccessRules.ALL_STAFF)    // getStoreById
    @Operation(summary = "List products by store -- Access: All Store & Branch Staff")
    public ResponseEntity<List<ProductDTO>> getStoreById(@PathVariable Long storeId,
                                                         @Parameter(hidden = true) @RequestHeader("Authorization") String jwt) throws Exception {

        return ResponseEntity.ok(
                productService.getProductsByStoreId(
                        storeId

                )
        );

    }


    @PatchMapping("/{id}")
    @PreAuthorize(AccessRules.STORE_LEVEL)  // update
    @Operation(summary = "Update product -- Access: Store Owner / Store Manager")
    public ResponseEntity<ProductDTO> update(@PathVariable Long id,
                                             @Valid @RequestBody ProductDTO productDTO,
                                             @Parameter(hidden = true) @RequestHeader("Authorization") String jwt) throws Exception {

        User user = userService.getUserFromJwtToken(jwt);
        return ResponseEntity.ok(
                productService.updateProduct(
                        id,
                        productDTO, user

                )
        );

    }

    @GetMapping("/store/{storeId}/search")
    @PreAuthorize(AccessRules.ALL_STAFF)    // searchByKeyword
    @Operation(summary = "Search store products by name, brand, or SKU -- Access: All Store & Branch Staff")
    public ResponseEntity<List<ProductDTO>> searchByKeyword(@PathVariable Long storeId,
                                                         @RequestParam String keyword,
                                                         @Parameter(hidden = true) @RequestHeader("Authorization") String jwt) throws Exception {

        return ResponseEntity.ok(
                productService.searchByKeyword(
                        storeId,
                        keyword

                )
        );

    }


    @DeleteMapping("/{id}")
    @PreAuthorize(AccessRules.STORE_LEVEL)  // delete
    @Operation(summary = "Delete product -- Access: Store Owner / Store Manager")
    public ResponseEntity<ApiResponse> delete(@PathVariable Long id,
                                              @Parameter(hidden = true) @RequestHeader("Authorization") String jwt) throws Exception {

        User user = userService.getUserFromJwtToken(jwt);
        productService.deleteProduct(
                id,
                user

        );

        ApiResponse apiResponse = new ApiResponse();
        apiResponse.setMessage("Product deleted Successfully");

        return ResponseEntity.ok(
                apiResponse
        );



    }
























}
