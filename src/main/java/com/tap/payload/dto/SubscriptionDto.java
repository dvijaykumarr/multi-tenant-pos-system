package com.tap.payload.dto;

import com.tap.mapper.StoreMapper;
import com.tap.modal.Subscription;
import com.tap.modal.SubscriptionPlan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionDto {

    private Long id;
    private StoreDto store;
    private SubscriptionPlan plan;
    private String status;
    private String paymentStatus;
    private String paymentGateway;
    private String transactionId;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static SubscriptionDto fromEntity(Subscription sub) {
        if (sub == null) {
            return null;
        }
        return SubscriptionDto.builder()
                .id(sub.getId())
                .store(sub.getStore() != null ? StoreMapper.toDto(sub.getStore()) : null)
                .plan(sub.getPlan())
                .status(sub.getStatus())
                .paymentStatus(sub.getPaymentStatus())
                .paymentGateway(sub.getPaymentGateway())
                .transactionId(sub.getTransactionId())
                .startDate(sub.getStartDate())
                .endDate(sub.getEndDate())
                .createdAt(sub.getCreatedAt())
                .updatedAt(sub.getUpdatedAt())
                .build();
    }
}
