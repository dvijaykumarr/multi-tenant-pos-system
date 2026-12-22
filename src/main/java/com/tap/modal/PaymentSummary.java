package com.tap.modal;

import com.tap.domain.PaymentType;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class PaymentSummary {

    @Enumerated(EnumType.STRING)
    private PaymentType type;

    private Double totalAmount;
    private int transactionCount;
    private double percentage;
}
