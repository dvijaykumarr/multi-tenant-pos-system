package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.modal.PaymentSummary;
import com.tap.payload.branchAnalytics.*;
import com.tap.service.BranchAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/branch-analytics")
@Tag(name = "Analytics - Branch", description = "Branch daily sales, top cashiers/products, and payment insights")
public class BranchAnalyticsController {

    private final BranchAnalyticsService branchAnalyticsService;

    @GetMapping("/daily-sales")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)       // ADDED above each @GetMapping
    @Operation(summary = "Get branch daily sales chart -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<List<DailySalesDTO>> getDailySalesChart(
            @RequestParam @Positive(message = "Branch ID must be positive") Long branchId,
            @RequestParam(defaultValue = "7") @Positive(message = "Days must be positive") int days
    ) {
        return ResponseEntity.ok(branchAnalyticsService.getDailySalesChart(branchId, days));
    }


    @GetMapping("/top-products")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)       // ADDED above each @GetMapping
    @Operation(summary = "Get top-selling branch products -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<List<ProductPerformanceDTO>> getTopProductsByQuantity(@RequestParam Long branchId)
    {
        return ResponseEntity.ok(branchAnalyticsService.getTopProductsByQuantityWithPercentage(branchId));
    }


    @GetMapping("/top-cashiers")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)
    @Operation(summary = "Get top cashiers by revenue -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<List<CashierPerformanceDTO>> getTopCashiersByRevenue(
            @RequestParam Long branchId
    ) {
        return ResponseEntity.ok(branchAnalyticsService.getTopCashierPerformanceByOrders(branchId));
    }

    @GetMapping("/category-sales")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)
    @Operation(summary = "Get category-wise sales breakdown -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<List<CategorySalesDTO>> getCategoryWiseSalesBreakdown(
            @RequestParam Long branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return ResponseEntity.ok(branchAnalyticsService.getCategoryWiseSalesBreakdown(branchId, targetDate));
    }

    @GetMapping("/today-overview")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)
    @Operation(summary = "Get today's branch KPI overview -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<BranchDashboardOverviewDTO> getTodayOverview(
            @RequestParam Long branchId
    ) {
        return ResponseEntity.ok(branchAnalyticsService.getBranchOverview(branchId));
    }

    @GetMapping("/payment-breakdown")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)
    @Operation(summary = "Get branch payment method breakdown -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<List<PaymentSummary>> getPaymentBreakdown(
            @RequestParam Long branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return ResponseEntity.ok(
                branchAnalyticsService.getPaymentMethodBreakdown(branchId, targetDate)
        );
    }

}
