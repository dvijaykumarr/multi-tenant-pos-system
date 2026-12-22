package com.tap.payload.dto;

import com.tap.domain.OrderStatus;
import com.tap.domain.PaymentType;
import com.tap.modal.Customer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OrderDto {

    private Long id;

    @PositiveOrZero(message = "Subtotal must be non-negative")
    private Double subtotal;

    @PositiveOrZero(message = "Tax rate must be non-negative")
    private Double taxRate;

    @PositiveOrZero(message = "Tax amount must be non-negative")
    private Double taxAmount;

    private String discountType;

    @PositiveOrZero(message = "Discount value must be non-negative")
    private Double discountValue;

    @PositiveOrZero(message = "Discount amount must be non-negative")
    private Double discountAmount;

    @PositiveOrZero(message = "Total amount must be non-negative")
    private Double totalAmount;

    private String note;

    private LocalDateTime createdAt;

    private Long branchId;
    private Long customerId;

    private BranchDTO branch;
    private UserDto cashier;
    private Customer customer;

    @NotNull(message = "Payment type is required")
    private PaymentType paymentType;

    private OrderStatus status;

    @Valid
    @NotEmpty(message = "Order must contain at least one item")
    private List<OrderItemDTO> items;
}
