package com.tap.mapper;

import com.tap.modal.Store;
import com.tap.modal.User;
import com.tap.payload.dto.StoreDto;

public class StoreMapper {

    public static StoreDto toDto(Store store) {
        StoreDto storeDto = new StoreDto();
        storeDto.setId(store.getId());
        storeDto.setBrand(store.getBrand());
        storeDto.setDescription(store.getDescription());
        storeDto.setStoreAdmin(store.getStoreAdmin() != null ? UserMapper.toDto(store.getStoreAdmin()) : null);
        storeDto.setStoreType(store.getStoreType());
        storeDto.setContact(store.getContact());
        storeDto.setCreatedAt(store.getCreatedAt());
        storeDto.setUpdatedAt(store.getUpdatedAt());
        storeDto.setStatus(store.getStatus());
        storeDto.setTaxRate(store.getTaxRate() != null ? store.getTaxRate() : 18.0);
        storeDto.setCurrency(store.getCurrency() != null && !store.getCurrency().isBlank() ? store.getCurrency() : "INR");
        storeDto.setReceiptFooter(store.getReceiptFooter());
        storeDto.setRejectionReason(store.getRejectionReason());
        return storeDto;
    }

    public static Store toEntity(StoreDto storeDto, User storeAdmin) {
        Store store = new Store();
        store.setId(storeDto.getId());
        store.setBrand(storeDto.getBrand());
        store.setDescription(storeDto.getDescription());
        store.setStoreAdmin(storeAdmin);
        store.setStoreType(storeDto.getStoreType());
        store.setContact(storeDto.getContact());
        store.setTaxRate(storeDto.getTaxRate() != null ? storeDto.getTaxRate() : 18.0);
        store.setCurrency(storeDto.getCurrency() != null && !storeDto.getCurrency().isBlank() ? storeDto.getCurrency() : "INR");
        store.setReceiptFooter(storeDto.getReceiptFooter());
        store.setCreatedAt(storeDto.getCreatedAt());
        store.setUpdatedAt(storeDto.getUpdatedAt());
        return store;
    }
}
