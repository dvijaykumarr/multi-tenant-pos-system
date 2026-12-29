package com.tap.service;

import com.tap.domain.UserRole;
import com.tap.modal.Branch;
import com.tap.modal.Store;
import com.tap.modal.User;
import com.tap.repository.BranchRepository;
import com.tap.repository.StoreRepository;
import com.tap.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantAccessServiceTest {

    @Mock private UserService userService;
    @Mock private StoreRepository storeRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private TenantAccessService tenantAccessService;

    private Store storeA;
    private Store storeB;
    private Branch branchA1;
    private Branch branchA2;

    @BeforeEach
    void setUp() {
        storeA = new Store();
        storeA.setId(1L);
        storeB = new Store();
        storeB.setId(2L);

        branchA1 = Branch.builder().id(11L).name("A1").store(storeA).build();
        branchA2 = Branch.builder().id(12L).name("A2").store(storeA).build();
    }

    @Test
    void assertSameStore_allowsPlatformAdminToAccessAnyStore() throws Exception {
        User superAdmin = new User();
        superAdmin.setId(1L);
        superAdmin.setRole(UserRole.ROLE_ADMIN);
        when(userService.getCurrentUser()).thenReturn(superAdmin);

        assertThatCode(() -> tenantAccessService.assertSameStore(storeB)).doesNotThrowAnyException();
    }

    @Test
    void assertSameStore_blocksStoreManagerFromAccessingAnotherStore() throws Exception {
        User storeMgrA = new User();
        storeMgrA.setId(2L);
        storeMgrA.setRole(UserRole.ROLE_STORE_MANAGER);
        storeMgrA.setStore(storeA);
        when(userService.getCurrentUser()).thenReturn(storeMgrA);

        assertThatCode(() -> tenantAccessService.assertSameStore(storeA)).doesNotThrowAnyException();
        assertThatThrownBy(() -> tenantAccessService.assertSameStore(storeB))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("another store");
    }

    @Test
    void assertSameBranch_blocksBranchManagerFromAccessingSiblingBranchInSameStore() throws Exception {
        User branchMgrA1 = new User();
        branchMgrA1.setId(3L);
        branchMgrA1.setRole(UserRole.ROLE_BRANCH_MANAGER);
        branchMgrA1.setStore(storeA);
        branchMgrA1.setBranch(branchA1);
        when(userService.getCurrentUser()).thenReturn(branchMgrA1);

        assertThatCode(() -> tenantAccessService.assertSameBranch(branchA1)).doesNotThrowAnyException();
        assertThatThrownBy(() -> tenantAccessService.assertSameBranch(branchA2))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("another branch");
    }
}
