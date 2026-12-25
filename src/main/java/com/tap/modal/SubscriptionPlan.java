package com.tap.modal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class SubscriptionPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @NotBlank(message = "Plan name is required")
    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;

    @NotNull(message = "Price is required")
    @Min(value = 0, message = "Price must be non-negative")
    private Double price;

    @NotBlank(message = "Billing cycle is required")
    @Column(nullable = false, length = 20)
    private String billingCycle;

    @NotNull(message = "Max branches is required")
    @Min(value = 1, message = "Max branches must be at least 1")
    private Integer maxBranches;

    @NotNull(message = "Max users is required")
    @Min(value = 1, message = "Max users must be at least 1")
    private Integer maxUsers;

    @NotNull(message = "Max products is required")
    @Min(value = 1, message = "Max products must be at least 1")
    private Integer maxProducts;

    @Builder.Default
    @Column(nullable = false, columnDefinition = "TINYINT(1) DEFAULT 1")
    private Boolean active = true;

    @Builder.Default
    private Boolean enableAdvancedReports = false;

    @Builder.Default
    private Boolean enableInventory = true;

    @Builder.Default
    private Boolean enableIntegrations = false;

    @Builder.Default
    private Boolean enableEcommerce = false;

    @Builder.Default
    private Boolean enableInvoiceBranding = false;

    @Builder.Default
    private Boolean prioritySupport = false;

    @Builder.Default
    private Boolean enableMultiLocation = false;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "subscription_plan_features", joinColumns = @JoinColumn(name = "plan_id"))
    @Column(name = "feature")
    @Builder.Default
    private List<String> extraFeatures = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (active == null) active = true;
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    @JsonProperty("advancedReports")
    public Boolean getAdvancedReports() {
        return Boolean.TRUE.equals(enableAdvancedReports);
    }

    @JsonProperty("inventory")
    public Boolean getInventory() {
        return Boolean.TRUE.equals(enableInventory);
    }

    @JsonProperty("integrations")
    public Boolean getIntegrations() {
        return Boolean.TRUE.equals(enableIntegrations);
    }

    @JsonProperty("ecommerce")
    public Boolean getEcommerce() {
        return Boolean.TRUE.equals(enableEcommerce);
    }

    @JsonProperty("invoiceBranding")
    public Boolean getInvoiceBranding() {
        return Boolean.TRUE.equals(enableInvoiceBranding);
    }

    @JsonProperty("multiLocation")
    public Boolean getMultiLocation() {
        return Boolean.TRUE.equals(enableMultiLocation);
    }
}
