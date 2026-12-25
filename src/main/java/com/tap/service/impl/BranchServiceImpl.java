package com.tap.service.impl;

import com.tap.domain.UserRole;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.exceptions.UserException;
import com.tap.mapper.BranchMapper;
import com.tap.modal.Branch;
import com.tap.modal.Store;
import com.tap.modal.User;
import com.tap.payload.dto.BranchDTO;
import com.tap.repository.BranchRepository;
import com.tap.repository.StoreRepository;
import com.tap.service.BranchService;
import com.tap.service.TenantAccessService;
import com.tap.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BranchServiceImpl implements BranchService {

    private final BranchRepository branchRepository;
    private final StoreRepository storeRepository;
    private final UserService userService;
    private final TenantAccessService tenantAccessService;

    @Override
    public BranchDTO createBranch(BranchDTO branchDTO) throws UserException {
        User currentUser = userService.getCurrentUser();

        Store store = storeRepository.findById(branchDTO.getStoreId())
                .orElseThrow(() -> new ResourceNotFoundException("Store not found"));

        try {
            checkAuthority(currentUser, store);
        } catch (AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            throw new UserException(e.getMessage());
        }

        Branch branch = BranchMapper.toEntity(branchDTO, store);
        Branch savedBranch = branchRepository.save(branch);
        return BranchMapper.toDTO(savedBranch);
    }

    @Override
    public BranchDTO updateBranch(Long id, BranchDTO branchDTO) throws Exception {
        Branch existing = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not exist..."));

        User currentUser = userService.getCurrentUser();

        boolean isBranchManagerOfThisBranch = currentUser.getRole() == UserRole.ROLE_BRANCH_MANAGER
                && currentUser.getBranch() != null
                && currentUser.getBranch().getId().equals(id);

        if (!isBranchManagerOfThisBranch) {
            checkAuthority(currentUser, existing.getStore());
        }

        existing.setName(branchDTO.getName());
        existing.setWorkingDays(branchDTO.getWorkingDays());
        existing.setEmail(branchDTO.getEmail());
        existing.setPhone(branchDTO.getPhone());
        existing.setAddress(branchDTO.getAddress());
        existing.setOpenTime(branchDTO.getOpenTime());
        existing.setCloseTime(branchDTO.getCloseTime());
        existing.setUpdatedAt(LocalDateTime.now());

        Branch updatedBranch = branchRepository.save(existing);
        return BranchMapper.toDTO(updatedBranch);
    }

    @Override
    public void deleteBranch(Long id) throws Exception {
        Branch existing = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not exist..."));

        User currentUser = userService.getCurrentUser();
        checkAuthority(currentUser, existing.getStore());

        branchRepository.delete(existing);
    }

    @Override
    public BranchDTO getBranchById(Long id) throws Exception {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not exist..."));

        tenantAccessService.assertSameBranch(branch);
        return BranchMapper.toDTO(branch);
    }

    @Override
    public List<BranchDTO> getAllBranchesByStoreId(Long storeId) throws Exception {
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new ResourceNotFoundException("Store not found"));

        User currentUser = userService.getCurrentUser();
        checkAuthority(currentUser, store);

        List<Branch> branches = branchRepository.findByStoreId(storeId);
        return branches.stream()
                .map(BranchMapper::toDTO)
                .collect(Collectors.toList());
    }

    private void checkAuthority(User user, Store store) {
        if (tenantAccessService.isPlatformAdmin(user)) {
            return;
        }
        boolean isStoreAdmin = user.getRole() == UserRole.ROLE_STORE_ADMIN;
        boolean isStoreManager = user.getRole() == UserRole.ROLE_STORE_MANAGER;

        Store userStore = tenantAccessService.resolveUserStore(user);
        boolean isSameStore = store != null && userStore != null && store.getId().equals(userStore.getId());

        if (!((isStoreAdmin || isStoreManager) && isSameStore)) {
            throw new AccessDeniedException("You don't have permission to manage this branch");
        }
    }
}
