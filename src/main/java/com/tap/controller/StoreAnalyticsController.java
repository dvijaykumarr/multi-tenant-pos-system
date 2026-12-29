package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.payload.dto.CategorySalesDTO;
import com.tap.payload.storeAnalytics.*;
import com.tap.service.StoreAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/store/analytics")
@Tag(name = "Analytics - Store", description = "Store-wide sales trends, branch performance, and alerts")
public class StoreAnalyticsController {

    private final StoreAnalyticsService storeAnalyticsService;


    @GetMapping("/{storeAdminId}/overview")
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @Operation(summary = "Get store KPI overview -- Access: Store Owner / Store Manager")
    public StoreOverviewDTO getStoreOverview(@PathVariable @Positive(message = "Store admin ID must be positive") Long storeAdminId) {
        return storeAnalyticsService.getSToreOverview(storeAdminId);
    }

    @PreAuthorize(AccessRules.STORE_LEVEL)
    @GetMapping("/{storeAdminId}/sales-trends")
    @Operation(summary = "Get store sales trends -- Access: Store Owner / Store Manager")
    public TimeSeriesDataDTO getSalesTrends(@PathVariable Long storeAdminId,
                                            @RequestParam String period) {
        return storeAnalyticsService.getSalesTrends(storeAdminId, period); // implement logic if needed
    }

    // 📅 Monthly Sales Chart (line)
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @GetMapping("/{storeAdminId}/sales/monthly")
    @Operation(summary = "Get monthly sales series -- Access: Store Owner / Store Manager")
    public List<TimeSeriesPointDTO> getMonthlySales(@PathVariable Long storeAdminId) {
        return storeAnalyticsService.getMonthlySalesGraph(storeAdminId);
    }

    // 🗓️ Daily Sales Chart (line)
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @GetMapping("/{storeAdminId}/sales/daily")
    @Operation(summary = "Get daily sales series -- Access: Store Owner / Store Manager")
    public List<TimeSeriesPointDTO> getDailySales(@PathVariable Long storeAdminId) {
        return storeAnalyticsService.getDailySalesGraph(storeAdminId);
    }

    // 📚 Sales by Product Category (pie/bar)
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @GetMapping("/{storeAdminId}/sales/category")
    @Operation(summary = "Get store sales by category -- Access: Store Owner / Store Manager")
    public List<CategorySalesDTO> getSalesByCategory(@PathVariable Long storeAdminId) {
        return storeAnalyticsService.getSalesByCategory(storeAdminId);
    }

    // 💳 Sales by Payment Method (pie)
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @GetMapping("/{storeAdminId}/sales/payment-method")
    @Operation(summary = "Get store sales by payment method -- Access: Store Owner / Store Manager")
    public List<PaymentInsightDTO> getSalesByPaymentMethod(@PathVariable Long storeAdminId) {
        return storeAnalyticsService.getSalesByPaymentMethod(storeAdminId);
    }

    // 📍 Sales by Branch (bar)
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @GetMapping("/{storeAdminId}/sales/branch")
    @Operation(summary = "Get store sales by branch -- Access: Store Owner / Store Manager")
    public List<BranchSalesDTO> getSalesByBranch(@PathVariable Long storeAdminId) {
        return storeAnalyticsService.getSalesByBranch(storeAdminId);
    }

    // 💵 Payment Breakdown (Cash, UPI, Card)
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @GetMapping("/{storeAdminId}/payments")
    @Operation(summary = "Get store payment breakdown -- Access: Store Owner / Store Manager")
    public List<PaymentInsightDTO> getPaymentBreakdown(@PathVariable Long storeAdminId) {
        return storeAnalyticsService.getPaymentBreakdown(storeAdminId);
    }

    // 🏘️ Branch Performance
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @GetMapping("/{storeAdminId}/branch-performance")
    @Operation(summary = "Get branch performance comparison -- Access: Store Owner / Store Manager")
    public BranchPerformanceDTO getBranchPerformance(@PathVariable Long storeAdminId) {
        return storeAnalyticsService.getBranchPerformance(storeAdminId);
    }

    // ⚠️ Alerts and Health Monitoring
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @GetMapping("/{storeAdminId}/alerts")
    @Operation(summary = "Get store operational alerts -- Access: Store Owner / Store Manager")
    public StoreAlertDTO getStoreAlerts(@PathVariable Long storeAdminId) {
        return storeAnalyticsService.getStoreAlert(storeAdminId);
    }
}
