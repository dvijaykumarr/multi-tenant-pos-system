package com.tap.controller;

import com.tap.configuration.AccessRules;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.modal.Store;
import com.tap.modal.Subscription;
import com.tap.modal.SubscriptionPlan;
import com.tap.payload.dto.SubscriptionDto;
import com.tap.repository.StoreRepository;
import com.tap.repository.SubscriptionPlanRepository;
import com.tap.repository.SubscriptionRepository;
import com.tap.service.TenantAccessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/subscriptions")
@Tag(name = "Subscriptions", description = "Store plan subscriptions, upgrades, cancellations, and admin billing status")
public class SubscriptionController {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final StoreRepository storeRepository;
    private final TenantAccessService tenantAccessService;

    @PostMapping("/subscribe")
    @PreAuthorize(AccessRules.STORE_ADMIN)
    @Transactional(rollbackFor = Exception.class)
    @Operation(summary = "Subscribe store to plan -- Access: Store Owner only")
    public ResponseEntity<SubscriptionDto> subscribeToPlan(
            @RequestParam Long storeId,
            @RequestParam Long planId,
            @RequestParam(defaultValue = "RAZORPAY") String gateway,
            @RequestParam(required = false) String transactionId
    ) {
        return ResponseEntity.ok(createOrReplaceSubscription(storeId, planId, gateway, transactionId));
    }

    @PostMapping("/upgrade")
    @PreAuthorize(AccessRules.STORE_ADMIN)
    @Transactional(rollbackFor = Exception.class)
    @Operation(summary = "Upgrade store subscription plan -- Access: Store Owner only")
    public ResponseEntity<SubscriptionDto> upgradeSubscription(
            @RequestParam Long storeId,
            @RequestParam Long planId,
            @RequestParam(defaultValue = "RAZORPAY") String gateway,
            @RequestParam(required = false) String transactionId
    ) {
        return ResponseEntity.ok(createOrReplaceSubscription(storeId, planId, gateway, transactionId));
    }

    @GetMapping("/store/{storeId}")
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @Operation(summary = "List subscriptions by store -- Access: Store Owner / Store Manager")
    public ResponseEntity<List<SubscriptionDto>> getStoreSubscriptions(
            @PathVariable Long storeId,
            @RequestParam(required = false) String status
    ) {
        tenantAccessService.assertSameStore(storeId);
        List<Subscription> subs = (status != null && !status.isBlank())
                ? subscriptionRepository.findByStoreIdAndStatus(storeId, status.trim().toUpperCase())
                : subscriptionRepository.findByStoreIdOrderByCreatedAtDesc(storeId);
        return ResponseEntity.ok(subs.stream().map(SubscriptionDto::fromEntity).toList());
    }

    @PutMapping("/{id}/activate")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Transactional(rollbackFor = Exception.class)
    @Operation(summary = "Activate subscription -- Access: Super Admin only")
    public ResponseEntity<SubscriptionDto> activateSubscription(@PathVariable Long id) {
        Subscription sub = subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));
        sub.setStatus("ACTIVE");
        sub.setPaymentStatus("PAID");
        return ResponseEntity.ok(SubscriptionDto.fromEntity(subscriptionRepository.save(sub)));
    }

    @PutMapping("/{id}/cancel")
    @PreAuthorize(AccessRules.STORE_ADMIN + " or " + AccessRules.PLATFORM_ADMIN)
    @Transactional(rollbackFor = Exception.class)
    @Operation(summary = "Cancel subscription -- Access: Store Owner / Super Admin")
    public ResponseEntity<SubscriptionDto> cancelSubscription(@PathVariable Long id) {
        Subscription sub = subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));
        tenantAccessService.assertSameStore(sub.getStore());
        sub.setStatus("CANCELLED");
        return ResponseEntity.ok(SubscriptionDto.fromEntity(subscriptionRepository.save(sub)));
    }

    @PutMapping("/{id}/payment-status")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Transactional(rollbackFor = Exception.class)
    @Operation(summary = "Update subscription payment status -- Access: Super Admin only")
    public ResponseEntity<SubscriptionDto> updatePaymentStatus(
            @PathVariable Long id,
            @RequestParam String status
    ) {
        Subscription sub = subscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found"));
        sub.setPaymentStatus(status.trim().toUpperCase());
        return ResponseEntity.ok(SubscriptionDto.fromEntity(subscriptionRepository.save(sub)));
    }

    @GetMapping("/admin")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Operation(summary = "List all platform subscriptions -- Access: Super Admin only")
    public ResponseEntity<List<SubscriptionDto>> getAllSubscriptions(
            @RequestParam(required = false) String status
    ) {
        List<Subscription> subs = (status != null && !status.isBlank())
                ? subscriptionRepository.findByStatusOrderByCreatedAtDesc(status.trim().toUpperCase())
                : subscriptionRepository.findAll();
        return ResponseEntity.ok(subs.stream().map(SubscriptionDto::fromEntity).toList());
    }

    @GetMapping("/admin/expiring")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Operation(summary = "List expiring subscriptions -- Access: Super Admin only")
    public ResponseEntity<List<SubscriptionDto>> getExpiringSubscriptions(
            @RequestParam(defaultValue = "7") int days
    ) {
        LocalDate today = LocalDate.now();
        return ResponseEntity.ok(
                subscriptionRepository.findByEndDateBetween(today, today.plusDays(days))
                        .stream()
                        .map(SubscriptionDto::fromEntity)
                        .toList()
        );
    }

    @GetMapping("/admin/count")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    @Operation(summary = "Count subscriptions by status -- Access: Super Admin only")
    public ResponseEntity<Long> countByStatus(@RequestParam(defaultValue = "ACTIVE") String status) {
        return ResponseEntity.ok(subscriptionRepository.countByStatus(status.trim().toUpperCase()));
    }

    private SubscriptionDto createOrReplaceSubscription(
            Long storeId,
            Long planId,
            String gateway,
            String transactionId
    ) {
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new ResourceNotFoundException("Store not found"));
        tenantAccessService.assertSameStore(store);

        SubscriptionPlan plan = subscriptionPlanRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found"));
        if (!Boolean.TRUE.equals(plan.getActive())) {
            throw new IllegalStateException("Selected subscription plan is currently inactive");
        }

        List<Subscription> existingActive = subscriptionRepository.findByStoreIdAndStatus(storeId, "ACTIVE");
        for (Subscription prev : existingActive) {
            prev.setStatus("CANCELLED");
            subscriptionRepository.save(prev);
        }

        LocalDate start = LocalDate.now();
        LocalDate end = "YEARLY".equalsIgnoreCase(plan.getBillingCycle())
                ? start.plusYears(1)
                : start.plusMonths(1);

        Subscription created = Subscription.builder()
                .store(store)
                .plan(plan)
                .status("ACTIVE")
                .paymentStatus("PAID")
                .paymentGateway(gateway != null && !gateway.isBlank() ? gateway.trim().toUpperCase() : "RAZORPAY")
                .transactionId(transactionId != null && !transactionId.isBlank()
                        ? transactionId.trim()
                        : "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .startDate(start)
                .endDate(end)
                .build();

        return SubscriptionDto.fromEntity(subscriptionRepository.save(created));
    }
}
