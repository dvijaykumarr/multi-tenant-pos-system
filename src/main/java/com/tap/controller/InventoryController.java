package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.payload.dto.InventoryDTO;
import com.tap.payload.dto.InventoryImportItemDTO;
import com.tap.payload.dto.InventoryImportResultDTO;
import com.tap.payload.response.ApiResponse;
import com.tap.service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/api/inventories")
@Tag(name = "Inventory", description = "Branch-level stock tracking and bulk CSV inventory import")
public class InventoryController {


    private final InventoryService inventoryService;

    @PostMapping()
    @PreAuthorize(AccessRules.BRANCH_LEVEL)  // create
    public ResponseEntity<InventoryDTO> create(@Valid @RequestBody InventoryDTO inventoryDTO) throws Exception {

        return ResponseEntity.ok(inventoryService.createInventory(inventoryDTO));

    }

    @PutMapping("/{id}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)  // update
    public ResponseEntity<InventoryDTO> update(@Valid @RequestBody InventoryDTO inventoryDTO,
                                               @PathVariable Long id) throws Exception {

        return ResponseEntity.ok(inventoryService.updateInventory(id, inventoryDTO));

    }

    @DeleteMapping("/{id}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)  // delete
    public ResponseEntity<ApiResponse> delete(@PathVariable Long id) throws Exception {

        inventoryService.deleteInventory(id);

        ApiResponse apiResponse = new ApiResponse();
        apiResponse.setMessage("Deleted Inventory...");

        return ResponseEntity.ok(apiResponse);

    }

    @GetMapping("/{id}")
    @PreAuthorize(AccessRules.ALL_STAFF)
    public ResponseEntity<InventoryDTO> getById(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(inventoryService.getInventoryById(id));
    }

    @GetMapping("/branch/{branchId}/product/{productId}")
    @PreAuthorize(AccessRules.ALL_STAFF) // getInventoryByProductAndBranchId
    public ResponseEntity<InventoryDTO> getInventoryByProductAndBranchId(
            @PathVariable Long productId,
            @PathVariable Long branchId)

            throws Exception {

        return ResponseEntity.ok(inventoryService.getInventoryByProductIdAndBranchId(productId,branchId));

    }

    @GetMapping("/branch/{branchId}")
    @PreAuthorize(AccessRules.ALL_STAFF)     // getInventoryByBranch
    public ResponseEntity<List<InventoryDTO>> getInventoryByBranch(@PathVariable Long branchId) throws Exception {

        return ResponseEntity.ok(inventoryService.getAllInventoryByBranchId(branchId));

    }

    @PostMapping("/branch/{branchId}/import")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)
    @Operation(summary = "Bulk CSV inventory upsert", description = "Upserts stock rows matched by productId or store SKU within a single transaction")
    public ResponseEntity<InventoryImportResultDTO> importCsv(
            @PathVariable Long branchId,
            @Valid @RequestBody List<InventoryImportItemDTO> items) throws Exception {

        return ResponseEntity.ok(inventoryService.importInventoryCsv(branchId, items));
    }




}
