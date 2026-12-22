package com.tap.mapper;

import com.tap.modal.Order;
import com.tap.payload.dto.OrderDto;
import com.tap.payload.dto.OrderItemMapper;

import java.util.Collections;
import java.util.stream.Collectors;

public class OrderMapper {

    public static OrderDto toDTO(Order order) {
        return OrderDto.builder()
                .id(order.getId())
                .subtotal(order.getSubtotal())
                .taxRate(order.getTaxRate())
                .taxAmount(order.getTaxAmount())
                .discountType(order.getDiscountType())
                .discountValue(order.getDiscountValue())
                .discountAmount(order.getDiscountAmount())
                .totalAmount(order.getTotalAmount())
                .note(order.getNote())
                .branch(order.getBranch() != null ? BranchMapper.toDTO(order.getBranch()) : null)
                .customerId(order.getCustomer() != null ? order.getCustomer().getId() : null)
                .branchId(order.getBranch() != null ? order.getBranch().getId() : null)
                .cashier(order.getCashier() != null ? UserMapper.toDto(order.getCashier()) : null)
                .customer(order.getCustomer())
                .paymentType(order.getPaymentType())
                .status(order.getStatus())
                .createdAt(order.getCreatedAt())
                .items(order.getItems() != null
                        ? order.getItems().stream().map(OrderItemMapper::toDTO).collect(Collectors.toList())
                        : Collections.emptyList())
                .build();
    }
}
