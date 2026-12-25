package com.tap.service.impl;

import com.tap.exceptions.ResourceNotFoundException;
import com.tap.mapper.InventoryMapper;
import com.tap.modal.Branch;
import com.tap.modal.Inventory;
import com.tap.modal.Product;
import com.tap.payload.dto.InventoryDTO;
import com.tap.repository.BranchRepository;
import com.tap.repository.InventoryRepository;
import com.tap.repository.ProductRepository;
import com.tap.service.InventoryService;
import com.tap.service.TenantAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InventoryServiceImpl implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final TenantAccessService tenantAccessService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InventoryDTO createInventory(InventoryDTO inventoryDTO) throws Exception {
        if (inventoryDTO.getBranchId() == null || inventoryDTO.getProductId() == null) {
            throw new IllegalArgumentException("Branch ID and Product ID are required");
        }

        Branch branch = branchRepository.findById(inventoryDTO.getBranchId())
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
        tenantAccessService.assertSameBranch(branch);

        Product product = productRepository.findById(inventoryDTO.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        if (branch.getStore() == null || product.getStore() == null
                || !branch.getStore().getId().equals(product.getStore().getId())) {
            throw new AccessDeniedException("Product does not belong to this branch's store");
        }

        Optional<Inventory> existing = inventoryRepository
                .findAllForUpdateByProductIdAndBranchId(product.getId(), branch.getId())
                .stream()
                .findFirst();

        Inventory savedInventory;
        if (existing.isPresent()) {
            Inventory inventory = existing.get();
            inventory.setQuantity(inventoryDTO.getQuantity());
            savedInventory = inventoryRepository.save(inventory);
        } else {
            Inventory inventory = InventoryMapper.toEntity(inventoryDTO, branch, product);
            savedInventory = inventoryRepository.save(inventory);
        }

        return InventoryMapper.toDTO(savedInventory);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InventoryDTO updateInventory(Long id, InventoryDTO inventoryDTO) throws Exception {
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found"));
        tenantAccessService.assertSameBranch(inventory.getBranch());
        inventory.setQuantity(inventoryDTO.getQuantity());
        Inventory updatedInventory = inventoryRepository.save(inventory);
        return InventoryMapper.toDTO(updatedInventory);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteInventory(Long id) throws Exception {
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found"));
        tenantAccessService.assertSameBranch(inventory.getBranch());
        inventoryRepository.delete(inventory);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryDTO getInventoryById(Long id) throws Exception {
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found"));
        tenantAccessService.assertSameBranch(inventory.getBranch());
        return InventoryMapper.toDTO(inventory);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryDTO getInventoryByProductIdAndBranchId(Long productId, Long branchId) {
        tenantAccessService.assertSameBranch(branchId);
        Inventory inventory = inventoryRepository.findByProductIdAndBranchId(productId, branchId);
        if (inventory == null) {
            throw new ResourceNotFoundException("Inventory not found for product " + productId + " in branch " + branchId);
        }
        return InventoryMapper.toDTO(inventory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventoryDTO> getAllInventoryByBranchId(Long branchId) {
        tenantAccessService.assertSameBranch(branchId);
        List<Inventory> inventories = inventoryRepository.findByBranchId(branchId);
        return inventories.stream()
                .map(InventoryMapper::toDTO)
                .collect(Collectors.toList());
    }
}
