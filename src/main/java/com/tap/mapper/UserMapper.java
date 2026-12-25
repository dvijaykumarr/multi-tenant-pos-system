package com.tap.mapper;

import com.tap.modal.User;
import com.tap.payload.dto.UserDto;

public class UserMapper {


    public static UserDto toDto(User savedUser) {

        UserDto userDto = new UserDto();
        userDto.setId(savedUser.getId());
        userDto.setFullName(savedUser.getFullName());
        userDto.setEmail(savedUser.getEmail());
        userDto.setRole(savedUser.getRole());
        userDto.setCreatedAt(savedUser.getCreatedAt());
        userDto.setUpdatedAt(savedUser.getUpdatedAt());
        userDto.setLastLogin(savedUser.getLastLogin());
        userDto.setPhone(savedUser.getPhone());
        userDto.setEnabled(savedUser.getEnabled());
        userDto.setStoreId(savedUser.getStore() != null ? savedUser.getStore().getId() : null);   // ← new
        userDto.setBranchId(savedUser.getBranch() != null ? savedUser.getBranch().getId() : null); // ← new

        return userDto;
    }

    public static User toEntity(UserDto userDto){
        User createdUser = new User();
//        createdUser.setId(userDto.getId());
        createdUser.setEmail(userDto.getEmail());
        createdUser.setFullName(userDto.getFullName());
        createdUser.setRole(userDto.getRole());
        createdUser.setCreatedAt(userDto.getCreatedAt());
        createdUser.setUpdatedAt(userDto.getUpdatedAt());
        createdUser.setLastLogin(userDto.getLastLogin());
        createdUser.setPhone(userDto.getPhone());
        createdUser.setPassword(userDto.getPassword());
        createdUser.setEnabled(userDto.getEnabled() != null ? userDto.getEnabled() : true);
        return createdUser;
    }


}
