package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.modal.Customer;
import com.tap.payload.response.ApiResponse;
import com.tap.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/customers")
@Tag(name = "Customers", description = "Store-scoped customer directory, search, and loyalty points")
public class CustomerController {

    private final CustomerService customerService;


    @PostMapping()
    @PreAuthorize(AccessRules.ALL_STAFF)    // create
    @Operation(summary = "Create customer -- Access: All Store & Branch Staff")
    public ResponseEntity<Customer> create(@Valid @RequestBody Customer customer){
        return ResponseEntity.ok(customerService.createCustomer(customer));
    }


    @PutMapping("/{id}")
    @PreAuthorize(AccessRules.ALL_STAFF)    // update
    @Operation(summary = "Update customer -- Access: All Store & Branch Staff")
    public ResponseEntity<Customer> update(@Valid @RequestBody Customer customer,
                                           @PathVariable Long id) throws Exception {
        return ResponseEntity.ok(customerService.updateCustomer(id, customer));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(AccessRules.STORE_LEVEL)  // delete
    @Operation(summary = "Delete customer -- Access: Store Owner / Store Manager")
    public ResponseEntity<ApiResponse> delete(@PathVariable Long id) throws Exception {
         customerService.deleteCustomer(id);

         ApiResponse apiResponse = new ApiResponse();
         apiResponse.setMessage("Customer deleted");

         return ResponseEntity.ok(apiResponse);
    }


    @GetMapping()
    @PreAuthorize(AccessRules.ALL_STAFF) // getAll
    @Operation(summary = "List store customers -- Access: All Store & Branch Staff")
    public ResponseEntity<List<Customer>> getAll() throws Exception {
        return ResponseEntity.ok(customerService.getAllCustomers());
    }

    @GetMapping("/{id}")
    @PreAuthorize(AccessRules.ALL_STAFF)
    @Operation(summary = "Get customer by ID -- Access: All Store & Branch Staff")
    public ResponseEntity<Customer> getById(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(customerService.getCustomer(id));
    }

    @GetMapping("/search")
    @PreAuthorize(AccessRules.ALL_STAFF)    // search
    @Operation(summary = "Search store customers -- Access: All Store & Branch Staff")
    public ResponseEntity<List<Customer>> search(@RequestParam String q) throws Exception {
        return ResponseEntity.ok(customerService.searchCustomers(q));
    }

    @PatchMapping("/{id}/loyalty-points")
    @PreAuthorize(AccessRules.ALL_STAFF)
    @Operation(summary = "Add customer loyalty points -- Access: All Store & Branch Staff")
    public ResponseEntity<Customer> addLoyaltyPoints(
            @PathVariable Long id,
            @RequestParam @Positive(message = "Points must be positive") int points
    ) throws Exception {
        return ResponseEntity.ok(customerService.addLoyaltyPoints(id, points));
    }




}
