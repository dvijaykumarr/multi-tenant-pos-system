package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.domain.UserRole;
import com.tap.mapper.UserMapper;
import com.tap.modal.User;
import com.tap.payload.dto.UserDto;
import com.tap.payload.response.ApiResponse;

import com.tap.service.EmployeeService;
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
@RequestMapping("/api/employees")
@Tag(name = "Employees", description = "Store/branch staff onboarding, status toggling, and password resets")
public class EmployeeController {

    private final EmployeeService employeeService;

    @PostMapping("/store/{storeId}")
    @PreAuthorize(AccessRules.STORE_ADMIN)    // createStoreEmployee
    @Operation(summary = "Create store-level employee -- Access: Store Owner only")
    public ResponseEntity<UserDto> createStoreEmployee(@Valid @RequestBody UserDto userDto,
                                                       @PathVariable Long storeId) throws Exception {
        UserDto employee = employeeService.createStoreEmployee(userDto, storeId);

        return ResponseEntity.ok(employee);
    }

    @PostMapping("/branch/{branchId}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)    // createBranchEmployee
    @Operation(summary = "Create branch-level employee -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<UserDto> createBranchEmployee(@Valid @RequestBody UserDto userDto,
                                                       @PathVariable Long branchId) throws Exception {
        UserDto employee = employeeService.createBranchEmployee(userDto, branchId);

        return ResponseEntity.ok(employee);
    }

    @PutMapping("/{id}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)    // updateEmployee
    @Operation(summary = "Update employee details or access -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<UserDto> updateEmployee(@Valid @RequestBody UserDto userDto,
                                                        @PathVariable Long id) throws Exception {
        User employee = employeeService.updateEmployee(id, userDto);

        return ResponseEntity.ok(UserMapper.toDto(employee));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(AccessRules.STORE_ADMIN)    // deleteEmployee
    @Operation(summary = "Delete employee -- Access: Store Owner only")
    public ResponseEntity<ApiResponse> deleteEmployee(@PathVariable Long id) throws Exception {
       employeeService.deleteEmployee(id);

       ApiResponse apiResponse = new ApiResponse();
       apiResponse.setMessage("Employee deleted");

       return ResponseEntity.ok(apiResponse);

    }

    @GetMapping("/store/{id}")
    @PreAuthorize(AccessRules.STORE_LEVEL)    // storeEmployee
    @Operation(summary = "List store employees -- Access: Store Owner / Store Manager")
    public ResponseEntity<List<UserDto>> storeEmployee(@PathVariable Long id,
                                              @RequestParam(required = false)UserRole userRole) throws Exception {
        List<UserDto> employee = employeeService.findStoreEmployees(id, userRole);

        return ResponseEntity.ok(employee);
    }

    @GetMapping("/branch/{id}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)   // branchEmployee
    @Operation(summary = "List branch employees -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<List<UserDto>> branchEmployee(@PathVariable Long id,
                                                    @RequestParam(required = false)UserRole userRole) throws Exception {
        List<UserDto> employee = employeeService.findBranchEmployees(id, userRole);

        return ResponseEntity.ok(employee);
    }





}
