package com.tap.service.impl;

import com.tap.domain.StoreStatus;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.exceptions.UserException;
import com.tap.mapper.StoreMapper;
import com.tap.modal.Store;
import com.tap.modal.StoreContact;
import com.tap.modal.User;
import com.tap.payload.dto.StoreDto;
import com.tap.repository.StoreRepository;
import com.tap.repository.UserRepository;
import com.tap.service.StoreService;
import com.tap.service.TenantAccessService;
import com.tap.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;


@Service
@RequiredArgsConstructor
public class StoreServiceImpl implements StoreService {

    private final StoreRepository storeRepository;
    private final UserService userService;
    private final UserRepository userRepository;
    private final TenantAccessService tenantAccessService;


    @Override
    public StoreDto createStore(StoreDto storeDto, User user) {

        Store store = StoreMapper.toEntity(storeDto, user);
        Store savedStore = storeRepository.save(store);
        if (user != null && user.getStore() == null) {
            user.setStore(savedStore);
            userRepository.save(user);
        }

        return StoreMapper.toDto(savedStore);
    }

    @Override
    public StoreDto getStoreById(Long id) throws Exception {

        Store store = storeRepository.findById(id).orElseThrow(
                ()-> new ResourceNotFoundException("Store not found...")
        );
        tenantAccessService.assertSameStore(store);

        return StoreMapper.toDto(store);
    }

    @Override
    public List<StoreDto> getAllStores() {


        List<Store> dtos = storeRepository.findAll();
        return dtos.stream().map(StoreMapper::toDto).collect(Collectors.toList());
    }

    @Override
    public List<StoreDto> getStoresByStatus(StoreStatus status) {
        return storeRepository.findByStatus(status).stream()
                .map(StoreMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public Store getStoreByAdmin() throws UserException {

        User admin = userService.getCurrentUser();
        return storeRepository.findByStoreAdminId(admin.getId());
    }

    @Override
    public StoreDto updateStore(Long id, StoreDto storeDto) throws Exception {

        User currentUser = userService.getCurrentUser();

        // find store using URL id
        Store existing = storeRepository.findById(id)
                .orElseThrow(() -> new Exception("Store not found"));

        // security check: store admin of this store or platform admin
        boolean isOwner = existing.getStoreAdmin() != null
                && existing.getStoreAdmin().getId().equals(currentUser.getId());
        if (!isOwner && !tenantAccessService.isPlatformAdmin(currentUser)) {
            throw new AccessDeniedException("You are not authorized to update this store");
        }

        existing.setBrand(storeDto.getBrand());
        existing.setDescription(storeDto.getDescription());

        if(storeDto.getStoreType() != null){
            existing.setStoreType(storeDto.getStoreType());
        }

        if (storeDto.getTaxRate() != null) {
            existing.setTaxRate(storeDto.getTaxRate());
        }

        if (storeDto.getCurrency() != null && !storeDto.getCurrency().isBlank()) {
            existing.setCurrency(storeDto.getCurrency().trim());
        }

        if (storeDto.getReceiptFooter() != null) {
            existing.setReceiptFooter(storeDto.getReceiptFooter());
        }

        if(storeDto.getContact() != null){

            StoreContact contact = StoreContact.builder()
                    .address(storeDto.getContact().getAddress())
                    .phone(storeDto.getContact().getPhone())
                    .email(storeDto.getContact().getEmail())
                    .build();

            existing.setContact(contact);
        }

        Store updatedStore = storeRepository.save(existing);

        return StoreMapper.toDto(updatedStore);
    }

    @Override
    public void deleteStore(Long id) throws Exception {

        User currentUser = userService.getCurrentUser();

        Store store = storeRepository.findById(id)
                .orElseThrow(() -> new Exception("Store not found"));

        // security check
        if(!store.getStoreAdmin().getId().equals(currentUser.getId())){
            throw new AccessDeniedException("You are not authorized to delete this store");
        }

        storeRepository.delete(store);
    }

//    @Override
//    public StoreDto getStoreByEmployee() throws UserException {
//
//        User currentUser = userService.getCurrentUser();
//        if(currentUser == null){
//            throw  new UserException("You don't have permission to access this store");
//
//        }
//        return StoreMapper.toDto(currentUser.getStore());
//    }
    @Override
    public StoreDto getStoreByEmployee() throws UserException {

        User currentUser = userService.getCurrentUser();

        if(currentUser == null){
            throw new UserException("User not found");
        }

        if(currentUser.getStore() == null){
            throw new UserException("No store assigned to this employee");
        }

        return StoreMapper.toDto(currentUser.getStore());
    }

    @Override
    public StoreDto moderateStore(Long id, StoreStatus status, String reason) throws Exception {

        Store store = storeRepository.findById(id).orElseThrow(
                () -> new ResourceNotFoundException("Store not found...")
        );

        store.setStatus(status);
        if (status == StoreStatus.BLOCKED) {
            store.setRejectionReason(reason != null && !reason.isBlank() ? reason.trim() : null);
        } else if (status == StoreStatus.ACTIVE) {
            store.setRejectionReason(null);
        }
        Store updatedStore = storeRepository.save(store);
        return StoreMapper.toDto(updatedStore);
    }











}
