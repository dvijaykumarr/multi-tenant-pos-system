package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.payload.dto.ShiftReportDTO;
import com.tap.service.ShiftReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/shift-reports")
@Tag(name = "Shift Reports", description = "Cashier register shift lifecycle and daily shift summaries")
public class ShiftReportController {

    private final ShiftReportService shiftReportService;

    @PostMapping("/start")
    @PreAuthorize(AccessRules.CASHIER)       // startShift
    @Operation(summary = "Start cashier shift -- Access: Cashier only")
    public ResponseEntity<ShiftReportDTO> startShift() throws Exception {
        return ResponseEntity.ok(
                shiftReportService.startShift()
        );
    }

    @PatchMapping("/end")
    @PreAuthorize(AccessRules.CASHIER)       // endShift
    @Operation(summary = "End current cashier shift -- Access: Cashier only")
    public ResponseEntity<ShiftReportDTO> endShift() throws Exception {
        return ResponseEntity.ok(
                shiftReportService.endShift(null, null)
        );
    }

    @GetMapping("/current")
    @PreAuthorize(AccessRules.CASHIER)       // getCurrentShiftProgress
    @Operation(summary = "Get active shift live progress -- Access: Cashier only")
    public ResponseEntity<ShiftReportDTO> getCurrentShiftProgress() throws Exception {
        return ResponseEntity.ok(

                shiftReportService.getCurrentShiftProgress(null)
        );
    }


    @GetMapping("/cashier/{cashierId}/by-date")
    @PreAuthorize(AccessRules.ALL_STAFF) // getShiftReportByDate
    @Operation(summary = "Get shift report by cashier and date -- Access: All Store & Branch Staff")
    public ResponseEntity<ShiftReportDTO> getShiftReportByDate(
            @PathVariable Long cashierId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
            ) throws Exception {
        return ResponseEntity.ok(
                shiftReportService.getShiftReportByCashierAndDate(cashierId, date.atStartOfDay())
        );
    }

    @GetMapping("/cashier/{cashierId}")
    @PreAuthorize(AccessRules.ALL_STAFF)     // getShiftReportByCashier
    @Operation(summary = "List shift reports by cashier -- Access: All Store & Branch Staff")
    public ResponseEntity<List<ShiftReportDTO>> getShiftReportByCashier(
            @PathVariable Long cashierId
    ) throws Exception {
        return ResponseEntity.ok(

                shiftReportService.getShiftReportByCashierId(cashierId)
        );
    }


    @GetMapping("/branch/{branchId}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)  // getShiftReportByBranch
    @Operation(summary = "List shift reports by branch -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<List<ShiftReportDTO>> getShiftReportByBranch(
            @PathVariable Long branchId
    ) throws Exception {
        return ResponseEntity.ok(

                shiftReportService.getShiftReportByBranchId(branchId)
        );
    }



    @GetMapping
    @PreAuthorize(AccessRules.STORE_LEVEL)
    @Operation(summary = "List all store shift reports -- Access: Store Owner / Store Manager")
    public ResponseEntity<List<ShiftReportDTO>> getAllShiftReports() {
        return ResponseEntity.ok(shiftReportService.getAllShiftReports());
    }

    @GetMapping("/{id}")
    @PreAuthorize(AccessRules.ALL_STAFF)     // getShiftReportById
    @Operation(summary = "Get shift report by ID -- Access: All Store & Branch Staff")
    public ResponseEntity<ShiftReportDTO> getShiftReportById(
            @PathVariable Long id
    ) throws Exception {
        return ResponseEntity.ok(

                shiftReportService.getShiftReportById(id)
        );
    }






}
