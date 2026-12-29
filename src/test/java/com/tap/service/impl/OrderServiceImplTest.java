package com.tap.service.impl;

import com.tap.domain.OrderStatus;
import com.tap.domain.PaymentType;
import com.tap.domain.UserRole;
import com.tap.modal.*;
import com.tap.payload.dto.OrderDto;
import com.tap.payload.dto.OrderItemDTO;
import com.tap.repository.*;
import com.tap.service.TenantAccessService;
import com.tap.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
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
class OrderServiceImplTest {

    @Mock private OrderRepository orderRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private BranchRepository branchRepository;
    @Mock private InventoryRepository inventoryRepository;
    @Mock private UserService userService;
    @Mock private ProductRepository productRepository;
    @Mock private UserRepository userRepository;
    @Mock private TenantAccessService tenantAccessService;

    @InjectMocks
    private OrderServiceImpl orderService;

    private Store store;
    private Branch branch;
    private User cashier;
    private Category category;

    @BeforeEach
    void setUp() {
        store = new Store();
        store.setId(10L);
        store.setBrand("Demo Store");
        store.setTaxRate(12.0);

        category = Category.builder()
                .id(1L)
                .name("Beverages")
                .store(store)
                .build();

        branch = Branch.builder()
                .id(100L)
                .name("Main Branch")
                .store(store)
                .build();

        cashier = new User();
        cashier.setId(50L);
        cashier.setFullName("Cashier One");
        cashier.setEmail("cashier@demo.com");
        cashier.setRole(UserRole.ROLE_BRANCH_CASHIER);
        cashier.setBranch(branch);
        cashier.setStore(store);
    }

    @Test
    void createOrder_computesPricingServerSideIgnoresTamperedTotalAndAwardsLoyalty() throws Exception {
        Product product = Product.builder()
                .id(5L)
                .name("Whiskey 750ml")
                .sku("WSK-750")
                .sellingPrice(500.0)
                .category(category)
                .store(store)
                .build();

        Inventory inventory = Inventory.builder()
                .id(1L)
                .branch(branch)
                .product(product)
                .quantity(10)
                .build();

        Customer customer = Customer.builder()
                .id(77L)
                .fullName("John Doe")
                .loyaltyPoints(2)
                .store(store)
                .build();

        when(userService.getCurrentUser()).thenReturn(cashier);
        when(customerRepository.findById(77L)).thenReturn(Optional.of(customer));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(inventoryRepository.findAllForUpdateByProductIdAndBranchId(5L, 100L))
                .thenReturn(List.of(inventory));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(999L);
            return o;
        });

        OrderDto request = OrderDto.builder()
                .customerId(77L)
                .paymentType(PaymentType.UPI)
                .discountType("PERCENTAGE")
                .discountValue(10.0)
                .totalAmount(1.0) // tampered client value must be ignored
                .note("  VIP customer  ")
                .items(List.of(OrderItemDTO.builder().productId(5L).quantity(2).build()))
                .build();

        OrderDto result = orderService.createOrder(request);

        // subtotal = 1000, taxRate = 12% -> tax = 120, discount = 10% of 1000 = 100 -> total = 1020
        assertThat(result.getSubtotal()).isEqualTo(1000.0);
        assertThat(result.getTaxRate()).isEqualTo(12.0);
        assertThat(result.getTaxAmount()).isEqualTo(120.0);
        assertThat(result.getDiscountAmount()).isEqualTo(100.0);
        assertThat(result.getTotalAmount()).isEqualTo(1020.0);
        assertThat(result.getNote()).isEqualTo("VIP customer");
        assertThat(result.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(inventory.getQuantity()).isEqualTo(8);
        assertThat(customer.getLoyaltyPoints()).isEqualTo(12); // 2 + floor(1020 / 100)
        verify(customerRepository).save(customer);
    }

    @Test
    void createOrder_acquiresInventoryLocksInDeterministicTreeMapOrder() throws Exception {
        Product p5 = Product.builder().id(5L).name("Soda").sku("SOD-1").sellingPrice(50.0).category(category).store(store).build();
        Product p20 = Product.builder().id(20L).name("Beer").sku("BER-1").sellingPrice(100.0).category(category).store(store).build();

        Inventory inv5 = Inventory.builder().id(1L).branch(branch).product(p5).quantity(10).build();
        Inventory inv20 = Inventory.builder().id(2L).branch(branch).product(p20).quantity(10).build();

        when(userService.getCurrentUser()).thenReturn(cashier);
        when(productRepository.findById(5L)).thenReturn(Optional.of(p5));
        when(productRepository.findById(20L)).thenReturn(Optional.of(p20));
        when(inventoryRepository.findAllForUpdateByProductIdAndBranchId(5L, 100L)).thenReturn(List.of(inv5));
        when(inventoryRepository.findAllForUpdateByProductIdAndBranchId(20L, 100L)).thenReturn(List.of(inv20));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        // Submit unsorted productIds (20, 5, 20)
        OrderDto request = OrderDto.builder()
                .paymentType(PaymentType.CASH)
                .items(List.of(
                        OrderItemDTO.builder().productId(20L).quantity(1).build(),
                        OrderItemDTO.builder().productId(5L).quantity(3).build(),
                        OrderItemDTO.builder().productId(20L).quantity(2).build()
                ))
                .build();

        orderService.createOrder(request);

        InOrder inOrder = inOrder(inventoryRepository);
        inOrder.verify(inventoryRepository).findAllForUpdateByProductIdAndBranchId(5L, 100L);
        inOrder.verify(inventoryRepository).findAllForUpdateByProductIdAndBranchId(20L, 100L);
        assertThat(inv5.getQuantity()).isEqualTo(7);
        assertThat(inv20.getQuantity()).isEqualTo(7);
    }

    @Test
    void createOrder_throwsOnInsufficientStockWithoutSavingOrder() throws Exception {
        Product product = Product.builder().id(5L).name("Vodka").sku("VOD-1").sellingPrice(200.0).store(store).build();
        Inventory inventory = Inventory.builder().id(1L).branch(branch).product(product).quantity(1).build();

        when(userService.getCurrentUser()).thenReturn(cashier);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(inventoryRepository.findAllForUpdateByProductIdAndBranchId(5L, 100L)).thenReturn(List.of(inventory));

        OrderDto request = OrderDto.builder()
                .paymentType(PaymentType.CARD)
                .items(List.of(OrderItemDTO.builder().productId(5L).quantity(4).build()))
                .build();

        assertThatThrownBy(() -> orderService.createOrder(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient stock");

        verify(orderRepository, never()).save(any());
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    void createOrder_rejectsProductBelongingToAnotherStore() throws Exception {
        Store otherStore = new Store();
        otherStore.setId(99L);
        Product foreignProduct = Product.builder().id(5L).name("Foreign").sku("FOR-1").sellingPrice(100.0).store(otherStore).build();

        when(userService.getCurrentUser()).thenReturn(cashier);
        when(productRepository.findById(5L)).thenReturn(Optional.of(foreignProduct));

        OrderDto request = OrderDto.builder()
                .paymentType(PaymentType.CASH)
                .items(List.of(OrderItemDTO.builder().productId(5L).quantity(1).build()))
                .build();

        assertThatThrownBy(() -> orderService.createOrder(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not belong to this branch's store");

        verify(orderRepository, never()).save(any());
    }
}
