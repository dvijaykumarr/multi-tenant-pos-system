package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.domain.OrderStatus;
import com.tap.domain.PaymentType;
import com.tap.payload.dto.OrderDto;
import com.tap.payload.response.ApiResponse;
import com.tap.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/orders")
@Tag(name = "POS Orders", description = "Atomic POS checkout, server-side pricing, and order queries")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @PreAuthorize(AccessRules.POS_OPERATOR) // createOrder
    @Operation(summary = "Create POS order -- Access: Branch Manager / Cashier", description = "Computes subtotal/discount/GST server-side, locks inventory deterministically via TreeMap + PESSIMISTIC_WRITE, and accrues loyalty points")
    public ResponseEntity<OrderDto> createOrder(@Valid @RequestBody OrderDto orderDto) throws Exception {
        return ResponseEntity.ok(orderService.createOrder(orderDto));
    }


    @GetMapping("/{id}")
    @PreAuthorize(AccessRules.ALL_STAFF)    // getOrderById
    @Operation(summary = "Get order by ID -- Access: All Store & Branch Staff")
    public ResponseEntity<OrderDto> getOrderById(@PathVariable Long id) throws Exception {

        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @GetMapping("/branch/{branchId}")
    @PreAuthorize(AccessRules.ALL_STAFF) // getOrderByBranch
    @Operation(summary = "List branch orders with filters -- Access: All Store & Branch Staff")
    public ResponseEntity<List<OrderDto>> getOrderByBranch(@PathVariable Long branchId,
                                                           @RequestParam(required = false) Long customerId,
                                                           @RequestParam(required = false) Long cashierId,
                                                           @RequestParam(required = false)PaymentType paymentType,
                                                           @RequestParam(required = false)OrderStatus orderStatus) throws Exception {

        return ResponseEntity.ok(orderService.getOrdersByBranch(branchId, customerId, cashierId, paymentType, orderStatus));
    }


    @GetMapping("/cashier/{cashierId}")
    @PreAuthorize(AccessRules.ALL_STAFF)  // getOrderByCashier
    @Operation(summary = "List orders by cashier -- Access: All Store & Branch Staff")
    public ResponseEntity<List<OrderDto>> getOrderByCashier(@PathVariable Long cashierId) throws Exception {

        return ResponseEntity.ok(orderService.getOrderByCashier(cashierId));
    }

    @GetMapping("/today/branch/{id}")
    @PreAuthorize(AccessRules.ALL_STAFF)    // getTodayOrder
    @Operation(summary = "List today's branch orders -- Access: All Store & Branch Staff")
    public ResponseEntity<List<OrderDto>> getTodayOrder(@PathVariable Long id) throws Exception {

        return ResponseEntity.ok(orderService.getTodayOrdersByBranch(id));
    }


    @GetMapping("/customer/{id}")
    @PreAuthorize(AccessRules.ALL_STAFF)    // getCustomersOrder
    @Operation(summary = "List orders by customer -- Access: All Store & Branch Staff")
    public ResponseEntity<List<OrderDto>> getCustomersOrder(@PathVariable Long id) throws Exception {

        return ResponseEntity.ok(orderService.getOrdersByCustomerId(id));
    }

    @GetMapping("/recent/{branchId}")
    @PreAuthorize(AccessRules.ALL_STAFF)    // getRecentOrder
    @Operation(summary = "Get 5 most recent branch orders -- Access: All Store & Branch Staff")
    public ResponseEntity<List<OrderDto>> getRecentOrder(@PathVariable Long branchId) throws Exception {

        return ResponseEntity.ok(orderService.getTop5RecentOrdersByBranchID(branchId));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)
    @Operation(summary = "Delete order and restore stock -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<ApiResponse> deleteOrder(@PathVariable Long id) throws Exception {
        orderService.deleteOrder(id);
        ApiResponse res = new ApiResponse();
        res.setMessage("Order deleted successfully");
        return ResponseEntity.ok(res);
    }

}
