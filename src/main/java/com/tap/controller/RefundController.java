package com.tap.controller;

import com.tap.configuration.AccessRules;
import com.tap.payload.dto.RefundDTO;
import com.tap.payload.response.ApiResponse;
import com.tap.service.RefundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/refunds")
@Tag(name = "Refunds", description = "Idempotent partial/full order refunds and stock restoration")
public class RefundController {

    private final RefundService refundService;


    @PostMapping
    @PreAuthorize(AccessRules.POS_OPERATOR)  // createRefund
    @Operation(summary = "Create refund -- Access: Branch Manager / Cashier", description = "Locks target order, validates refundable balance (409 on duplicates), and restores inventory on full refund")
    public ResponseEntity<RefundDTO> createRefund(@Valid @RequestBody RefundDTO refundDTO) throws Exception {
        RefundDTO refund = refundService.createRefund(refundDTO);
        return ResponseEntity.ok(refund);
    }

    @GetMapping
    @PreAuthorize(AccessRules.STORE_LEVEL)   // getAllRefund
    @Operation(summary = "List all store refunds -- Access: Store Owner / Store Manager")
    public ResponseEntity<List<RefundDTO>> getAllRefund() throws Exception {
        List<RefundDTO> refund = refundService.getAllRefunds();
        return ResponseEntity.ok(refund);
    }

    @GetMapping("/cashier/{cashierId}")
    @PreAuthorize(AccessRules.ALL_STAFF)     // getRefundByCashier
    @Operation(summary = "List refunds by cashier -- Access: All Store & Branch Staff")
    public ResponseEntity<List<RefundDTO>> getRefundByCashier(
            @PathVariable Long cashierId
    ) throws Exception {
        List<RefundDTO> refund = refundService.getRefundByCashier(cashierId);
        return ResponseEntity.ok(refund);
    }

    @GetMapping("/branch/{branchId}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)  // getRefundByBranch
    @Operation(summary = "List refunds by branch -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<List<RefundDTO>> getRefundByBranch(
            @PathVariable Long branchId
    ) throws Exception {
        List<RefundDTO> refund = refundService.getRefundByBranch(branchId);
        return ResponseEntity.ok(refund);
    }


    @GetMapping("/shift/{shiftId}")
    @PreAuthorize(AccessRules.ALL_STAFF)     // getRefundByShift
    @Operation(summary = "List refunds by shift -- Access: All Store & Branch Staff")
    public ResponseEntity<List<RefundDTO>> getRefundByShift(
            @PathVariable Long shiftId
    ) throws Exception {
        List<RefundDTO> refund = refundService.getRefundByShiftReport(shiftId);
        return ResponseEntity.ok(refund);
    }

    @GetMapping("/cashier/{cashierId}/range")
    @PreAuthorize(AccessRules.ALL_STAFF) // getRefundByCashierAndDateRange
    @Operation(summary = "List refunds by cashier and date range -- Access: All Store & Branch Staff")
    public ResponseEntity<List<RefundDTO>> getRefundByCashierAndDateRange(
            @PathVariable Long cashierId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate
            ) throws Exception {
        List<RefundDTO> refund = refundService.getRefundByCashierIdAndDateRange(
                cashierId,
                startDate,
                endDate
        );
        return ResponseEntity.ok(refund);
    }

    @GetMapping("/{id}")
    @PreAuthorize(AccessRules.ALL_STAFF)     // getRefundById
    @Operation(summary = "Get refund by ID -- Access: All Store & Branch Staff")
    public ResponseEntity<RefundDTO> getRefundById(
            @PathVariable Long id
    ) throws Exception {
        RefundDTO refund = refundService.getRefundByID(id);
        return ResponseEntity.ok(refund);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)
    @Operation(summary = "Delete refund -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<ApiResponse> deleteRefund(@PathVariable Long id) throws Exception {
        refundService.deleteRefund(id);
        ApiResponse res = new ApiResponse();
        res.setMessage("Refund deleted successfully");
        return ResponseEntity.ok(res);
    }

}
