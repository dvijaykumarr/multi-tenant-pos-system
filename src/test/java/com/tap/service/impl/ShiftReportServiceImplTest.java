package com.tap.service.impl;

import com.tap.domain.OrderStatus;
import com.tap.domain.PaymentType;
import com.tap.domain.UserRole;
import com.tap.exceptions.ConflictException;
import com.tap.modal.*;
import com.tap.payload.dto.ShiftReportDTO;
import com.tap.repository.*;
import com.tap.service.TenantAccessService;
import com.tap.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShiftReportServiceImplTest {

    @Mock private ShiftReportRepository shiftReportRepository;
    @Mock private UserService userService;
    @Mock private RefundRepository refundRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @Mock private TenantAccessService tenantAccessService;

    @InjectMocks
    private ShiftReportServiceImpl shiftReportService;

    private User cashier;
    private Branch branch;

    @BeforeEach
    void setUp() {
        Store store = new Store();
        store.setId(1L);
        branch = Branch.builder().id(10L).name("Main").store(store).build();
        cashier = new User();
        cashier.setId(5L);
        cashier.setFullName("Cashier");
        cashier.setRole(UserRole.ROLE_BRANCH_CASHIER);
        cashier.setBranch(branch);
    }

    @Test
    void startShift_throwsConflictIfActiveShiftAlreadyOpen() throws Exception {
        ShiftReport openShift = ShiftReport.builder()
                .id(1L)
                .cashier(cashier)
                .shiftStart(LocalDateTime.now().minusHours(2))
                .build();

        when(userService.getCurrentUser()).thenReturn(cashier);
        when(shiftReportRepository.findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(cashier))
                .thenReturn(Optional.of(openShift));

        assertThatThrownBy(() -> shiftReportService.startShift())
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active shift is already open");
    }

    @Test
    void endShift_calculatesNetSalesExcludingCancelledAndRefundedOrders() throws Exception {
        LocalDateTime start = LocalDateTime.now().minusHours(4);
        LocalDateTime end = LocalDateTime.now();

        ShiftReport openShift = ShiftReport.builder()
                .id(9L)
                .cashier(cashier)
                .branch(branch)
                .shiftStart(start)
                .build();

        Product prod = Product.builder()
                .id(1L)
                .name("Juice")
                .sku("JUC-1")
                .sellingPrice(100.0)
                .category(Category.builder().id(1L).name("Drinks").build())
                .build();
        Order completedOrder = Order.builder()
                .id(1L)
                .totalAmount(500.0)
                .paymentType(PaymentType.CASH)
                .status(OrderStatus.COMPLETED)
                .items(List.of(OrderItem.builder().product(prod).quantity(5).price(500.0).build()))
                .build();
        Order cancelledOrder = Order.builder()
                .id(2L)
                .totalAmount(300.0)
                .paymentType(PaymentType.UPI)
                .status(OrderStatus.CANCELLED)
                .items(List.of())
                .build();
        Refund refund = Refund.builder()
                .id(11L)
                .order(completedOrder)
                .cashier(cashier)
                .branch(branch)
                .amount(100.0)
                .build();

        when(userService.getCurrentUser()).thenReturn(cashier);
        when(shiftReportRepository.findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(cashier))
                .thenReturn(Optional.of(openShift));
        when(refundRepository.findByCashierIdAndCreatedAtBetween(eq(5L), eq(start), any()))
                .thenReturn(List.of(refund));
        when(orderRepository.findByCashierAndCreatedAtBetween(eq(cashier), eq(start), any()))
                .thenReturn(List.of(completedOrder, cancelledOrder));
        when(shiftReportRepository.save(any(ShiftReport.class))).thenAnswer(inv -> inv.getArgument(0));

        ShiftReportDTO summary = shiftReportService.endShift(null, end);

        assertThat(summary.getTotalOrders()).isEqualTo(1);
        assertThat(summary.getTotalSales()).isEqualTo(500.0);
        assertThat(summary.getTotalRefunds()).isEqualTo(100.0);
        assertThat(summary.getNetSale()).isEqualTo(400.0);
    }
}
