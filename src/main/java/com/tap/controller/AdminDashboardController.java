package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.payload.adminAnalytics.DashBoardSummaryDTO;
import com.tap.payload.adminAnalytics.StoreRegistrationStateDTO;
import com.tap.payload.adminAnalytics.StoreStatusDistributionDTO;
import com.tap.service.AdminDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/super-admin")
@PreAuthorize(AccessRules.PLATFORM_ADMIN)
@Tag(name = "Super Admin Dashboard", description = "Platform-level store registration and status metrics (ROLE_ADMIN)")
public class AdminDashboardController {

    private final AdminDashboardService adminDashboardService;

    @GetMapping("/dashboard/summary")
    @Operation(summary = "Get platform store summary -- Access: Super Admin only")
    public ResponseEntity<DashBoardSummaryDTO> getDashboardSummary(){

        return ResponseEntity.ok(adminDashboardService.getDashboardSummary());
    }

    @GetMapping("/dashboard/store-registrations")
    @Operation(summary = "Get last 7 days store registrations -- Access: Super Admin only")
    public ResponseEntity<List<StoreRegistrationStateDTO>> getLast7DaysRegistrationStats(){

        return ResponseEntity.ok(adminDashboardService.getLast7DaysRegistrationStats());
    }

    @GetMapping("/dashboard/store-status-distribution")
    @Operation(summary = "Get store status distribution -- Access: Super Admin only")
    public ResponseEntity<StoreStatusDistributionDTO> getStoreStatusDistribution(){

        return ResponseEntity.ok(adminDashboardService.getStoreStatusDistribution());
    }
















}
