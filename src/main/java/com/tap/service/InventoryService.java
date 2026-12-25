package com.tap.service;

import com.tap.payload.dto.InventoryDTO;
import com.tap.payload.dto.InventoryImportItemDTO;
import com.tap.payload.dto.InventoryImportResultDTO;

import java.util.List;

public interface InventoryService {

    InventoryDTO createInventory(InventoryDTO inventoryDTO) throws Exception;
    InventoryDTO updateInventory(Long id, InventoryDTO inventoryDTO) throws Exception;
    void deleteInventory(Long id) throws Exception;
    InventoryDTO getInventoryById(Long id) throws Exception;
    InventoryDTO getInventoryByProductIdAndBranchId(Long productId, Long branchId);
    List<InventoryDTO> getAllInventoryByBranchId(Long branchId);
    InventoryImportResultDTO importInventoryCsv(Long branchId, List<InventoryImportItemDTO> items) throws Exception;
}
