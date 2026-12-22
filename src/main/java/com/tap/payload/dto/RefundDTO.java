package com.tap.payload.dto;

import com.tap.domain.PaymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundDTO {

    private Long id;

    private OrderDto order;

    @NotNull(message = "Order ID is required")
    @Positive(message = "Order ID must be positive")
    private Long orderId;

    @NotBlank(message = "Refund reason is required")
    private String reason;

    @Positive(message = "Refund amount must be greater than 0")
    private Double amount;

    private Long shiftReportId;

    private UserDto cashier;
    private String cashierName;

    private BranchDTO branch;
    private Long branchId;

    private LocalDateTime createdAt;
    private PaymentType paymentType;

    public RefundDTO(
            Long id,
            Long orderId,
            String reason,
            Double amount,
            String cashierName,
            Long shiftReportId,
            Long branchId,
            LocalDateTime createdAt
    ) {
        this.id = id;
        this.orderId = orderId;
        this.reason = reason;
        this.amount = amount;
        this.cashierName = cashierName;
        this.shiftReportId = shiftReportId;
        this.branchId = branchId;
        this.createdAt = createdAt;
    }
}
