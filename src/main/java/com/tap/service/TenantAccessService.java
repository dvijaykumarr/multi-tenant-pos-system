package com.tap.service;

import com.tap.domain.UserRole;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.modal.Branch;
import com.tap.modal.Store;
import com.tap.modal.User;
import com.tap.repository.BranchRepository;
import com.tap.repository.StoreRepository;
import com.tap.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TenantAccessService {

    private final UserService userService;
    private final StoreRepository storeRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    public User requireCurrentUser() {
        try {
            return userService.getCurrentUser();
        } catch (Exception e) {
            throw new AccessDeniedException("Authenticated user not found");
        }
    }

    public boolean isPlatformAdmin(User user) {
        return user != null && user.getRole() == UserRole.ROLE_ADMIN;
    }

    public Store resolveUserStore(User user) {
        if (user == null) {
            return null;
        }
        if (user.getStore() != null) {
            return user.getStore();
        }
        if (user.getBranch() != null && user.getBranch().getStore() != null) {
            return user.getBranch().getStore();
        }
        if (user.getRole() == UserRole.ROLE_STORE_ADMIN) {
            return storeRepository.findByStoreAdminId(user.getId());
        }
        return null;
    }

    public Store requireCurrentStore() {
        User currentUser = requireCurrentUser();
        Store store = resolveUserStore(currentUser);
        if (store == null) {
            throw new AccessDeniedException("No store assigned to current user");
        }
        return store;
    }

    public Long requireCurrentStoreId() {
        return requireCurrentStore().getId();
    }

    public void assertSameStore(Store targetStore) {
        if (targetStore == null) {
            User currentUser = requireCurrentUser();
            if (isPlatformAdmin(currentUser)) {
                return;
            }
            throw new AccessDeniedException("Resource is not associated with any store");
        }
        assertSameStore(targetStore.getId());
    }

    public void assertSameStore(Long targetStoreId) {
        User currentUser = requireCurrentUser();
        if (isPlatformAdmin(currentUser)) {
            return;
        }
        Long currentStoreId = requireCurrentStoreId();
        if (targetStoreId == null || !currentStoreId.equals(targetStoreId)) {
            throw new AccessDeniedException("You do not have permission to access another store's resources");
        }
    }

    public Branch assertSameBranch(Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found with id " + branchId));
        assertSameBranch(branch);
        return branch;
    }

    public void assertSameBranch(Branch branch) {
        if (branch == null) {
            throw new AccessDeniedException("Branch is required");
        }
        User currentUser = requireCurrentUser();
        if (isPlatformAdmin(currentUser)) {
            return;
        }
        assertSameStore(branch.getStore());

        if (currentUser.getRole() == UserRole.ROLE_BRANCH_MANAGER
                || currentUser.getRole() == UserRole.ROLE_BRANCH_CASHIER) {
            if (currentUser.getBranch() == null || !currentUser.getBranch().getId().equals(branch.getId())) {
                throw new AccessDeniedException("You do not have permission to access another branch's resources");
            }
        }
    }

    public void assertSameStoreAdmin(Long userOrAdminId) {
        User currentUser = requireCurrentUser();
        if (isPlatformAdmin(currentUser)) {
            return;
        }
        if (userOrAdminId == null) {
            throw new AccessDeniedException("Store admin ID is required");
        }
        User targetUser = userRepository.findById(userOrAdminId).orElse(null);
        Store targetStore = targetUser != null
                ? resolveUserStore(targetUser)
                : storeRepository.findByStoreAdminId(userOrAdminId);
        if (targetStore == null) {
            throw new AccessDeniedException("You do not have permission to access this store's analytics");
        }
        assertSameStore(targetStore);
    }

    public void assertCanAccessUser(User targetUser) {
        if (targetUser == null) {
            throw new ResourceNotFoundException("User not found");
        }
        User currentUser = requireCurrentUser();
        if (isPlatformAdmin(currentUser) || currentUser.getId().equals(targetUser.getId())) {
            return;
        }
        Store targetStore = resolveUserStore(targetUser);
        if (targetStore == null) {
            throw new AccessDeniedException("You do not have permission to access this user");
        }
        assertSameStore(targetStore);

        if (currentUser.getRole() == UserRole.ROLE_BRANCH_MANAGER
                || currentUser.getRole() == UserRole.ROLE_BRANCH_CASHIER) {
            if (currentUser.getBranch() == null
                    || targetUser.getBranch() == null
                    || !currentUser.getBranch().getId().equals(targetUser.getBranch().getId())) {
                throw new AccessDeniedException("You do not have permission to access another branch's employee");
            }
        }
    }
}
