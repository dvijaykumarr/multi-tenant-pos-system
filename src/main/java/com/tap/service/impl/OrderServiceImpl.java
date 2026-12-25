package com.tap.service.impl;

import com.tap.domain.OrderStatus;
import com.tap.domain.PaymentType;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.mapper.OrderMapper;
import com.tap.modal.*;
import com.tap.payload.dto.OrderDto;
import com.tap.repository.BranchRepository;
import com.tap.repository.CustomerRepository;
import com.tap.repository.InventoryRepository;
import com.tap.repository.OrderRepository;
import com.tap.repository.ProductRepository;
import com.tap.repository.UserRepository;
import com.tap.service.OrderService;
import com.tap.service.TenantAccessService;
import com.tap.service.UserService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final double DEFAULT_TAX_RATE = 18.0;

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final BranchRepository branchRepository;
    private final InventoryRepository inventoryRepository;
    private final UserService userService;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final TenantAccessService tenantAccessService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderDto createOrder(OrderDto orderDto) throws Exception {

        User cashier = userService.getCurrentUser();
        Branch branch = cashier.getBranch();
        if (branch == null && orderDto.getBranchId() != null) {
            Branch requestedBranch = branchRepository.findById(orderDto.getBranchId())
                    .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
            boolean isManager = requestedBranch.getManager() != null
                    && requestedBranch.getManager().getId().equals(cashier.getId());
            boolean sameStore = cashier.getStore() != null
                    && requestedBranch.getStore() != null
                    && requestedBranch.getStore().getId().equals(cashier.getStore().getId());
            if (isManager || sameStore) {
                branch = requestedBranch;
            }
        }
        if (branch == null) {
            throw new IllegalStateException("Cashier's branch not found. Assign a branch to this cashier account.");
        }

        if (orderDto.getItems() == null || orderDto.getItems().isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }
        if (orderDto.getPaymentType() == null) {
            throw new IllegalArgumentException("Payment type is required");
        }

        Customer customer = null;
        Long customerId = orderDto.getCustomerId() != null
                ? orderDto.getCustomerId()
                : (orderDto.getCustomer() != null ? orderDto.getCustomer().getId() : null);
        if (customerId != null) {
            customer = customerRepository.findById(customerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
            if (customer.getStore() != null && branch.getStore() != null
                    && !customer.getStore().getId().equals(branch.getStore().getId())) {
                throw new AccessDeniedException("Customer does not belong to this store");
            }
        }

        Order order = Order.builder()
                .branch(branch)
                .cashier(cashier)
                .customer(customer)
                .paymentType(orderDto.getPaymentType())
                .status(orderDto.getStatus() != null ? orderDto.getStatus() : OrderStatus.COMPLETED)
                .note(orderDto.getNote() != null && !orderDto.getNote().isBlank() ? orderDto.getNote().trim() : null)
                .build();

        final Long branchStoreId = branch.getStore() != null ? branch.getStore().getId() : null;
        List<OrderItem> orderItems = orderDto.getItems().stream().map(itemDTO -> {
            if (itemDTO.getQuantity() == null || itemDTO.getQuantity() <= 0) {
                throw new IllegalArgumentException("Item quantity must be greater than zero");
            }

            Product product = productRepository.findById(itemDTO.getProductId())
                    .orElseThrow(() -> new EntityNotFoundException("Product not found with id " + itemDTO.getProductId()));

            if (branchStoreId != null && product.getStore() != null
                    && !branchStoreId.equals(product.getStore().getId())) {
                throw new IllegalArgumentException("Product does not belong to this branch's store");
            }

            double unitPrice = product.getSellingPrice() != null ? product.getSellingPrice() : 0.0;
            return OrderItem.builder()
                    .product(product)
                    .quantity(itemDTO.getQuantity())
                    .price(round2(unitPrice * itemDTO.getQuantity()))
                    .order(order)
                    .build();
        }).toList();

        // Deduct branch inventory atomically in deterministic productId order to prevent deadlocks
        final Branch orderBranch = branch;
        Map<Long, Integer> qtyByProductId = new TreeMap<>();
        for (OrderItem item : orderItems) {
            qtyByProductId.merge(item.getProduct().getId(), item.getQuantity(), Integer::sum);
        }
        for (Map.Entry<Long, Integer> entry : qtyByProductId.entrySet()) {
            Long productId = entry.getKey();
            int requestedQty = entry.getValue();
            Inventory inventory = inventoryRepository
                    .findAllForUpdateByProductIdAndBranchId(productId, orderBranch.getId())
                    .stream()
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "Inventory not found for product ID " + productId + " in branch " + orderBranch.getName()));

            int availableQty = inventory.getQuantity() != null ? inventory.getQuantity() : 0;
            if (availableQty < requestedQty) {
                throw new IllegalStateException(
                        "Insufficient stock for product ID " + productId
                                + ". Available: " + availableQty + ", Requested: " + requestedQty);
            }
            inventory.setQuantity(availableQty - requestedQty);
            inventoryRepository.save(inventory);
        }

        // Server-side authoritative pricing: never trust client totalAmount
        double subtotal = round2(orderItems.stream().mapToDouble(OrderItem::getPrice).sum());

        double storeTaxRate = (branch.getStore() != null && branch.getStore().getTaxRate() != null && branch.getStore().getTaxRate() >= 0)
                ? branch.getStore().getTaxRate()
                : DEFAULT_TAX_RATE;
        double taxAmount = round2(subtotal * (storeTaxRate / 100.0));

        String rawDiscountType = orderDto.getDiscountType();
        double rawDiscountValue = orderDto.getDiscountValue() != null ? orderDto.getDiscountValue() : 0.0;
        String normalizedDiscountType = null;
        double clampedDiscountValue = 0.0;
        double discountAmount = 0.0;

        if (rawDiscountValue > 0) {
            String upperType = rawDiscountType != null ? rawDiscountType.trim().toUpperCase(Locale.ROOT) : "FIXED";
            if ("PERCENTAGE".equals(upperType) || "PERCENT".equals(upperType)) {
                normalizedDiscountType = "PERCENTAGE";
                clampedDiscountValue = Math.max(0.0, Math.min(rawDiscountValue, 100.0));
                discountAmount = round2(Math.min(subtotal, subtotal * (clampedDiscountValue / 100.0)));
            } else {
                normalizedDiscountType = "FIXED";
                clampedDiscountValue = round2(Math.max(0.0, Math.min(rawDiscountValue, subtotal)));
                discountAmount = clampedDiscountValue;
            }
        }

        double totalAmount = round2(Math.max(0.0, subtotal - discountAmount + taxAmount));

        order.setSubtotal(subtotal);
        order.setTaxRate(storeTaxRate);
        order.setTaxAmount(taxAmount);
        order.setDiscountType(normalizedDiscountType);
        order.setDiscountValue(clampedDiscountValue);
        order.setDiscountAmount(discountAmount);
        order.setTotalAmount(totalAmount);
        order.setItems(orderItems);

        Order savedOrder = orderRepository.save(order);
        if (customer != null && totalAmount >= 100.0) {
            int earnedPoints = (int) Math.floor(totalAmount / 100.0);
            int currentPoints = customer.getLoyaltyPoints() != null ? customer.getLoyaltyPoints() : 0;
            customer.setLoyaltyPoints(currentPoints + earnedPoints);
            customerRepository.save(customer);
        }
        return OrderMapper.toDTO(savedOrder);
    }

    @Override
    public OrderDto getOrderById(Long id) throws Exception {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id " + id));
        tenantAccessService.assertSameBranch(order.getBranch());
        return OrderMapper.toDTO(order);
    }

    @Override
    public List<OrderDto> getOrdersByBranch(
            Long branchId,
            Long customerId,
            Long cashierId,
            PaymentType paymentType,
            OrderStatus orderStatus
    ) throws Exception {
        tenantAccessService.assertSameBranch(branchId);
        return orderRepository.findByBranch_Id(branchId).stream()
                .filter(order -> customerId == null ||
                        (order.getCustomer() != null && order.getCustomer().getId().equals(customerId)))
                .filter(order -> cashierId == null ||
                        (order.getCashier() != null && order.getCashier().getId().equals(cashierId)))
                .filter(order -> paymentType == null || order.getPaymentType() == paymentType)
                .filter(order -> orderStatus == null ||
                        (order.getStatus() != null ? order.getStatus() : OrderStatus.COMPLETED) == orderStatus)
                .map(OrderMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<OrderDto> getOrderByCashier(Long cashierId) {
        User cashier = userRepository.findById(cashierId)
                .orElseThrow(() -> new ResourceNotFoundException("Cashier not found with id " + cashierId));
        tenantAccessService.assertCanAccessUser(cashier);
        return orderRepository.findByCashier_Id(cashierId).stream()
                .map(OrderMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteOrder(Long id) throws Exception {
        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id " + id));
        tenantAccessService.assertSameBranch(order.getBranch());

        if (order.getStatus() != OrderStatus.REFUNDED
                && order.getStatus() != OrderStatus.CANCELLED
                && order.getBranch() != null
                && order.getItems() != null) {
            Map<Long, Integer> qtyByProductId = new TreeMap<>();
            for (OrderItem item : order.getItems()) {
                if (item.getProduct() != null && item.getQuantity() != null && item.getQuantity() > 0) {
                    qtyByProductId.merge(item.getProduct().getId(), item.getQuantity(), Integer::sum);
                }
            }
            for (Map.Entry<Long, Integer> entry : qtyByProductId.entrySet()) {
                inventoryRepository
                        .findAllForUpdateByProductIdAndBranchId(entry.getKey(), order.getBranch().getId())
                        .stream()
                        .findFirst()
                        .ifPresent(inv -> {
                            int current = inv.getQuantity() != null ? inv.getQuantity() : 0;
                            inv.setQuantity(current + entry.getValue());
                            inventoryRepository.save(inv);
                        });
            }
        }

        orderRepository.delete(order);
    }

    @Override
    public List<OrderDto> getTodayOrdersByBranch(Long branchId) throws Exception {
        tenantAccessService.assertSameBranch(branchId);
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();

        return orderRepository.findByBranch_IdAndCreatedAtBetween(branchId, start, end).stream()
                .map(OrderMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<OrderDto> getOrdersByCustomerId(Long customerId) throws Exception {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        tenantAccessService.assertSameStore(customer.getStore());
        Long storeId = tenantAccessService.requireCurrentStoreId();
        return orderRepository.findByCustomer_IdAndBranch_Store_Id(customerId, storeId).stream()
                .map(OrderMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<OrderDto> getTop5RecentOrdersByBranchID(Long branchId) throws Exception {
        tenantAccessService.assertSameBranch(branchId);
        return orderRepository.findTop5ByBranch_IdOrderByCreatedAtDesc(branchId).stream()
                .map(OrderMapper::toDTO)
                .collect(Collectors.toList());
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
