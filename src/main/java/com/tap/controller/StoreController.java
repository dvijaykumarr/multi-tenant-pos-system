package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.domain.StoreStatus;
import com.tap.exceptions.UserException;
import com.tap.mapper.StoreMapper;
import com.tap.modal.Store;
import com.tap.modal.User;
import com.tap.payload.dto.StoreDto;
import com.tap.payload.response.ApiResponse;
import com.tap.service.StoreService;
import com.tap.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/stores")
@RequiredArgsConstructor
public class StoreController {

    private final StoreService storeService;
    private final UserService userService;


    @PostMapping
    @PreAuthorize(AccessRules.STORE_ADMIN)
    public ResponseEntity<StoreDto> createStore(@Valid @RequestBody StoreDto storeDto,
                                                @RequestHeader("Authorization") String jwt) throws UserException {

        User user = userService.getUserFromJwtToken(jwt);

        return ResponseEntity.ok(storeService.createStore(storeDto,user));

    }



    @GetMapping()
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    public ResponseEntity<List<StoreDto>> getAllStore(
                                                 @RequestParam(required = false) StoreStatus status,
                                                 @RequestHeader("Authorization") String jwt) throws Exception {

        User user = userService.getUserFromJwtToken(jwt);

        if (status != null) {
            return ResponseEntity.ok(storeService.getStoresByStatus(status));
        }

        return ResponseEntity.ok(storeService.getAllStores());

    }


    @GetMapping("/admin")
    @PreAuthorize(AccessRules.STORE_ADMIN)
    public ResponseEntity<StoreDto> getStoreByAdmin(
            @RequestHeader("Authorization") String jwt) throws Exception {

        return ResponseEntity.ok(StoreMapper.toDto(storeService.getStoreByAdmin()));

    }

    @GetMapping("/employee")
    @PreAuthorize(AccessRules.ALL_STAFF)
    public ResponseEntity<StoreDto> getStoreByEmployee(
            @RequestHeader("Authorization") String jwt) throws Exception {

        return ResponseEntity.ok(storeService.getStoreByEmployee());

    }


    @PutMapping("/{id}")
    @PreAuthorize(AccessRules.STORE_ADMIN + " or " + AccessRules.PLATFORM_ADMIN)
    public ResponseEntity<StoreDto> updateStore(@PathVariable Long id,
                                                @Valid @RequestBody StoreDto storeDto) throws Exception{

        return ResponseEntity.ok(storeService.updateStore(id,storeDto));

    }

    @PutMapping("/{id}/moderate")
    @PreAuthorize(AccessRules.PLATFORM_ADMIN)
    public ResponseEntity<StoreDto> moderateStore(@PathVariable Long id,
                                                  @RequestParam StoreStatus status,
                                                  @RequestParam(required = false) String reason
    ) throws Exception{

        return ResponseEntity.ok(storeService.moderateStore(id, status, reason));

    }


    @DeleteMapping("/{id}")
    @PreAuthorize(AccessRules.STORE_ADMIN)
    public ResponseEntity<ApiResponse> DeleteStore(@PathVariable Long id) throws Exception {

        storeService.deleteStore(id);
        ApiResponse apiResponse = new ApiResponse();
        apiResponse.setMessage("Store deleted successfully");
        return ResponseEntity.ok(apiResponse);

    }

    @GetMapping("/{id}")
    @PreAuthorize(AccessRules.ANY_USER)
    public ResponseEntity<StoreDto> getStoreById(@PathVariable Long id,
                                                 @RequestHeader("Authorization") String jwt) throws Exception {

        User user = userService.getUserFromJwtToken(jwt);


        return ResponseEntity.ok(storeService.getStoreById(id));

    }






}
