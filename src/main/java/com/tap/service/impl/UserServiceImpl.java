package com.tap.service.impl;

import com.tap.configuration.JwtProvider;
import com.tap.domain.UserRole;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.exceptions.UserException;
import com.tap.modal.Store;
import com.tap.modal.User;
import com.tap.repository.StoreRepository;
import com.tap.repository.UserRepository;
import com.tap.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final JwtProvider jwtProvider;
    private final StoreRepository storeRepository;

    @Override
    public User getUserFromJwtToken(String token) throws UserException {
        String email = jwtProvider.getEmailFromToken(token);
        User user = userRepository.findByEmail(email);
        if (user == null || Boolean.FALSE.equals(user.getEnabled())) {
            throw new UserException("Invalid Token!");
        }
        return user;
    }

    @Override
    public User getCurrentUser() throws UserException {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email);
        if (user == null || Boolean.FALSE.equals(user.getEnabled())) {
            throw new UserException("User not found");
        }
        return user;
    }

    @Override
    public User getUserByEmail(String email) throws UserException {
        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new UserException("User not found");
        }
        return user;
    }

    @Override
    public User getUserById(long id) throws UserException, Exception {
        User currentUser = getCurrentUser();
        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (currentUser.getRole() == UserRole.ROLE_ADMIN || currentUser.getId().equals(targetUser.getId())) {
            return targetUser;
        }

        Store currentStore = resolveStore(currentUser);
        Store targetStore = resolveStore(targetUser);
        if (currentStore == null || targetStore == null || !currentStore.getId().equals(targetStore.getId())) {
            throw new AccessDeniedException("You do not have permission to access this user");
        }

        if (currentUser.getRole() == UserRole.ROLE_BRANCH_MANAGER
                || currentUser.getRole() == UserRole.ROLE_BRANCH_CASHIER) {
            if (currentUser.getBranch() == null
                    || targetUser.getBranch() == null
                    || !currentUser.getBranch().getId().equals(targetUser.getBranch().getId())) {
                throw new AccessDeniedException("You do not have permission to access another branch's employee");
            }
        }

        return targetUser;
    }

    @Override
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    private Store resolveStore(User user) {
        if (user.getStore() != null) {
            return user.getStore();
        }
        if (user.getBranch() != null && user.getBranch().getStore() != null) {
            return user.getBranch().getStore();
        }
        if (user.getRole() == UserRole.ROLE_STORE_ADMIN) {
            return storeRepository.findByStoreAdminId(user.getId());
        }
        return null;
    }
}
