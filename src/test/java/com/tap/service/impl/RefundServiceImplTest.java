package com.tap.service.impl;

import com.tap.domain.OrderStatus;
import com.tap.domain.PaymentType;
import com.tap.domain.UserRole;
import com.tap.exceptions.ConflictException;
import com.tap.modal.*;
import com.tap.payload.dto.RefundDTO;
import com.tap.repository.*;
import com.tap.service.TenantAccessService;
import com.tap.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefundServiceImplTest {

    @Mock private UserService userService;
    @Mock private OrderRepository orderRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private ShiftReportRepository shiftReportRepository;
    @Mock private InventoryRepository inventoryRepository;
    @Mock private UserRepository userRepository;
    @Mock private TenantAccessService tenantAccessService;

    @InjectMocks
    private RefundServiceImpl refundService;

    private User cashier;
    private Branch branch;
    private Product product;
    private Order order;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        Store store = new Store();
        store.setId(1L);

        branch = Branch.builder().id(10L).name("Branch A").store(store).build();

        cashier = new User();
        cashier.setId(20L);
        cashier.setFullName("Cashier");
        cashier.setRole(UserRole.ROLE_BRANCH_CASHIER);
        cashier.setBranch(branch);

        product = Product.builder().id(30L).name("Cola").sku("COL-1").sellingPrice(100.0).store(store).build();
        inventory = Inventory.builder().id(40L).branch(branch).product(product).quantity(5).build();

        OrderItem item = OrderItem.builder().id(50L).product(product).quantity(2).price(200.0).build();
        order = Order.builder()
                .id(100L)
                .branch(branch)
                .cashier(cashier)
                .totalAmount(236.0)
                .paymentType(PaymentType.CASH)
                .status(OrderStatus.COMPLETED)
                .items(List.of(item))
                .build();
    }

    @Test
    void createRefund_fullRefundRestoresStockAndMarksOrderRefunded() throws Exception {
        when(userService.getCurrentUser()).thenReturn(cashier);
        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(refundRepository.findByOrderId(100L)).thenReturn(List.of());
        when(shiftReportRepository.findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(cashier))
                .thenReturn(Optional.empty());
        when(refundRepository.save(any(Refund.class))).thenAnswer(inv -> {
            Refund r = inv.getArgument(0);
            r.setId(77L);
            return r;
        });
        when(inventoryRepository.findAllForUpdateByProductIdAndBranchId(30L, 10L))
                .thenReturn(List.of(inventory));

        RefundDTO req = RefundDTO.builder()
                .orderId(100L)
                .reason("Damaged bottle")
                .amount(236.0)
                .build();

        RefundDTO res = refundService.createRefund(req);

        assertThat(res.getId()).isEqualTo(77L);
        assertThat(res.getAmount()).isEqualTo(236.0);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(inventory.getQuantity()).isEqualTo(7); // 5 + 2 restored
        verify(orderRepository).save(order);
        verify(inventoryRepository).save(inventory);
    }

    @Test
    void createRefund_partialRefundKeepsCompletedStatusAndRejectsExcessSubsequentRefund() throws Exception {
        when(userService.getCurrentUser()).thenReturn(cashier);
        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));
        when(refundRepository.findByOrderId(100L)).thenReturn(List.of());
        when(shiftReportRepository.findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(cashier))
                .thenReturn(Optional.empty());
        when(refundRepository.save(any(Refund.class))).thenAnswer(inv -> inv.getArgument(0));

        RefundDTO partialReq = RefundDTO.builder()
                .orderId(100L)
                .reason("Partial price adjustment")
                .amount(100.0)
                .build();

        refundService.createRefund(partialReq);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(inventoryRepository, never()).save(any());

        // Subsequent refund exceeding remaining 136.0
        Refund existing = Refund.builder().id(1L).amount(100.0).build();
        when(refundRepository.findByOrderId(100L)).thenReturn(List.of(existing));

        RefundDTO excessiveReq = RefundDTO.builder()
                .orderId(100L)
                .reason("Too high")
                .amount(150.0)
                .build();

        assertThatThrownBy(() -> refundService.createRefund(excessiveReq))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most 136.0");
    }

    @Test
    void createRefund_rejectsDuplicateOrCancelledOrderWithConflict() throws Exception {
        order.setStatus(OrderStatus.REFUNDED);
        when(userService.getCurrentUser()).thenReturn(cashier);
        when(orderRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(order));

        RefundDTO req = RefundDTO.builder()
                .orderId(100L)
                .reason("Duplicate")
                .amount(50.0)
                .build();

        assertThatThrownBy(() -> refundService.createRefund(req))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already been refunded");

        verify(refundRepository, never()).save(any());
    }
}
