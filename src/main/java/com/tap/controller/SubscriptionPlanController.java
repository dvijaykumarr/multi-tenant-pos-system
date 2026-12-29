package com.tap.controller;

import com.tap.configuration.AccessRules;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.modal.SubscriptionPlan;
import com.tap.payload.response.ApiResponse;
import com.tap.repository.SubscriptionPlanRepository;
import com.tap.repository.SubscriptionRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Subscription Plans", description = "SaaS subscription plan catalog and Super Admin plan CRUD")
public class SubscriptionPlanController {

    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final SubscriptionRepository subscriptionRepository;

    @Bean
    CommandLineRunner seedDefaultSubscriptionPlans() {
        return args -> {
            if (subscriptionPlanRepository.count() == 0) {
                subscriptionPlanRepository.saveAll(List.of(
                        SubscriptionPlan.builder()
                                .name("Starter")
                                .description("For single-branch retail stores")
                                .price(999.0)
                                .billingCycle("MONTHLY")
                                .maxBranches(1)
                                .maxUsers(5)
                                .maxProducts(500)
                                .active(true)
                                .enableInventory(true)
                                .enableInvoiceBranding(false)
                                .enableAdvancedReports(false)
                                .enableMultiLocation(false)
                                .prioritySupport(false)
                                .extraFeatures(List.of("POS Billing", "Basic Analytics", "Inventory Tracking"))
                                .build(),
                        SubscriptionPlan.builder()
                                .name("Growth")
                                .description("For growing multi-branch businesses")
                                .price(2499.0)
                                .billingCycle("MONTHLY")
                                .maxBranches(5)
                                .maxUsers(25)
                                .maxProducts(5000)
                                .active(true)
                                .enableInventory(true)
                                .enableAdvancedReports(true)
                                .enableMultiLocation(true)
                                .enableInvoiceBranding(true)
                                .prioritySupport(true)
                                .extraFeatures(List.of("Multi-Branch Analytics", "Shift Reports", "Priority Support"))
                                .build(),
                        SubscriptionPlan.builder()
                                .name("Enterprise")
                                .description("For large retail chains")
                                .price(5999.0)
                                .billingCycle("MONTHLY")
                                .maxBranches(50)
                                .maxUsers(250)
                                .maxProducts(50000)
                                .active(true)
                                .enableInventory(true)
                                .enableAdvancedReports(true)
                                .enableMultiLocation(true)
                                .enableInvoiceBranding(true)
                                .enableIntegrations(true)
                                .enableEcommerce(true)
                                .prioritySupport(true)
                                .extraFeatures(List.of("Unlimited Registers", "Custom Reports", "Dedicated Manager"))
                                .build()
                ));
            }
        };
    }

    @GetMapping("/api/subscription-plans")
    @PreAuthorize(AccessRules.ANY_USER)
    @Operation(summary = "List active subscription plans -- Access: Any Authenticated User")
    public ResponseEntity<List<SubscriptionPlan>> getActivePlans() {
        return ResponseEntity.ok(subscriptionPlanRepository.findByActiveTrueOrderByPriceAsc());
    }

    @GetMapping("/api/super-admin/subscription-plans")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Operation(summary = "List all subscription plans -- Access: Super Admin only")
    public ResponseEntity<List<SubscriptionPlan>> getAllPlansForAdmin() {
        return ResponseEntity.ok(subscriptionPlanRepository.findAll());
    }

    @GetMapping("/api/super-admin/subscription-plans/{id}")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Operation(summary = "Get subscription plan by ID -- Access: Super Admin only")
    public ResponseEntity<SubscriptionPlan> getPlanById(@PathVariable Long id) {
        SubscriptionPlan plan = subscriptionPlanRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found"));
        return ResponseEntity.ok(plan);
    }

    @PostMapping("/api/super-admin/subscription-plans")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Operation(summary = "Create subscription plan -- Access: Super Admin only")
    public ResponseEntity<SubscriptionPlan> createPlan(@Valid @RequestBody SubscriptionPlan plan) {
        plan.setId(null);
        if (plan.getActive() == null) plan.setActive(true);
        if (plan.getExtraFeatures() != null) {
            plan.setExtraFeatures(plan.getExtraFeatures().stream()
                    .filter(f -> f != null && !f.isBlank())
                    .map(String::trim)
                    .toList());
        }
        return ResponseEntity.ok(subscriptionPlanRepository.save(plan));
    }

    @PutMapping("/api/super-admin/subscription-plans/{id}")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Operation(summary = "Update subscription plan -- Access: Super Admin only")
    public ResponseEntity<SubscriptionPlan> updatePlan(
            @PathVariable Long id,
            @Valid @RequestBody SubscriptionPlan updated
    ) {
        SubscriptionPlan existing = subscriptionPlanRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found"));
        existing.setName(updated.getName());
        existing.setDescription(updated.getDescription());
        existing.setPrice(updated.getPrice());
        existing.setBillingCycle(updated.getBillingCycle());
        existing.setMaxBranches(updated.getMaxBranches());
        existing.setMaxUsers(updated.getMaxUsers());
        existing.setMaxProducts(updated.getMaxProducts());
        if (updated.getActive() != null) existing.setActive(updated.getActive());
        existing.setEnableAdvancedReports(Boolean.TRUE.equals(updated.getEnableAdvancedReports()));
        existing.setEnableInventory(Boolean.TRUE.equals(updated.getEnableInventory()));
        existing.setEnableIntegrations(Boolean.TRUE.equals(updated.getEnableIntegrations()));
        existing.setEnableEcommerce(Boolean.TRUE.equals(updated.getEnableEcommerce()));
        existing.setEnableInvoiceBranding(Boolean.TRUE.equals(updated.getEnableInvoiceBranding()));
        existing.setPrioritySupport(Boolean.TRUE.equals(updated.getPrioritySupport()));
        existing.setEnableMultiLocation(Boolean.TRUE.equals(updated.getEnableMultiLocation()));
        if (updated.getExtraFeatures() != null) {
            existing.setExtraFeatures(updated.getExtraFeatures().stream()
                    .filter(f -> f != null && !f.isBlank())
                    .map(String::trim)
                    .toList());
        }
        return ResponseEntity.ok(subscriptionPlanRepository.save(existing));
    }

    @DeleteMapping("/api/super-admin/subscription-plans/{id}")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Operation(summary = "Delete subscription plan -- Access: Super Admin only")
    public ResponseEntity<ApiResponse> deletePlan(@PathVariable Long id) {
        SubscriptionPlan existing = subscriptionPlanRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found"));
        if (subscriptionRepository.existsByPlanId(id)) {
            throw new IllegalStateException("Cannot delete a plan assigned to existing subscriptions. Deactivate it instead.");
        }
        subscriptionPlanRepository.delete(existing);
        ApiResponse res = new ApiResponse();
        res.setMessage("Subscription plan deleted successfully");
        return ResponseEntity.ok(res);
    }
}
