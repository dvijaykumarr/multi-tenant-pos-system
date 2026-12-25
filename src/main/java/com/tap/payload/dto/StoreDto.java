package com.tap.payload.dto;

import com.tap.domain.StoreStatus;
import com.tap.modal.StoreContact;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class StoreDto {

    private Long id;

    @NotBlank(message = "Store brand name is required")
    private String brand;

    private UserDto storeAdmin;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private String description;

    private String storeType;

    private StoreStatus status;

    @PositiveOrZero(message = "Tax rate must be non-negative")
    private Double taxRate;

    private String currency;

    private String receiptFooter;

    private String rejectionReason;

    @Valid
    private StoreContact contact;
}
