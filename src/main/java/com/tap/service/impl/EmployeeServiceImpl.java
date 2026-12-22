package com.tap.service.impl;

import com.tap.domain.UserRole;
import com.tap.mapper.UserMapper;
import com.tap.modal.Branch;
import com.tap.modal.Store;
import com.tap.modal.User;
import com.tap.payload.dto.UserDto;
import com.tap.repository.BranchRepository;
import com.tap.repository.StoreRepository;
import com.tap.repository.UserRepository;
import com.tap.service.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;


@Service
@RequiredArgsConstructor
public class EmployeeServiceImpl implements EmployeeService {

    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public UserDto createStoreEmployee(UserDto employee, Long storeId) throws Exception {

        assertAssignableRole(employee.getRole());

        Store store = storeRepository.findById(storeId).orElseThrow(
                () -> new Exception("Store not found")
        );

        Branch branch = null;
        if (employee.getBranchId() != null) {
            branch = branchRepository.findById(employee.getBranchId()).orElseThrow(
                    () -> new Exception("branch not found")
            );
        } else if (employee.getRole() == UserRole.ROLE_BRANCH_MANAGER) {
            throw new Exception("Branch ID is required to create branch manager ");
        }

        User user = UserMapper.toEntity(employee);
        user.setStore(store);
        user.setBranch(branch);
        user.setPassword(passwordEncoder.encode(employee.getPassword()));

        User savedEmployee = userRepository.save(user);
        if(employee.getRole() == UserRole.ROLE_BRANCH_MANAGER && branch != null){
            branch.setManager(savedEmployee);
            branchRepository.save(branch);
        }

        return UserMapper.toDto(savedEmployee);
    }

    @Override
    public UserDto createBranchEmployee(UserDto employee, Long branchId) throws Exception {

        Branch branch = branchRepository.findById(branchId).orElseThrow(
                () -> new Exception("branch not found")
        );

        //only these two roles are allowed  when you create a employee for branch
        if(employee.getRole() == UserRole.ROLE_BRANCH_CASHIER ||
        employee.getRole() == UserRole.ROLE_BRANCH_MANAGER){

            User user = UserMapper.toEntity(employee);
            user.setStore(branch.getStore());
            user.setBranch(branch);
            user.setPassword(passwordEncoder.encode(employee.getPassword()));
            User savedEmployee = userRepository.save(user);
            if (employee.getRole() == UserRole.ROLE_BRANCH_MANAGER) {
                branch.setManager(savedEmployee);
                branchRepository.save(branch);
            }
            return UserMapper.toDto(savedEmployee);

        }

        throw new Exception("Branch role not supported");
    }

    @Override
    public User updateEmployee(Long employeeId, UserDto employeeDetails) throws Exception {

        assertAssignableRole(employeeDetails.getRole());

        User existingEmployee = userRepository.findById(employeeId).orElseThrow(
                ()-> new Exception("Employee not exists with given id")
        );

        if (employeeDetails.getBranchId() != null) {
            Branch branch = branchRepository.findById(employeeDetails.getBranchId()).orElseThrow(
                    () -> new Exception("Branch not found")
            );
            existingEmployee.setBranch(branch);
        }

        existingEmployee.setEmail(employeeDetails.getEmail());
        existingEmployee.setFullName(employeeDetails.getFullName());
        if (employeeDetails.getPhone() != null) {
            existingEmployee.setPhone(employeeDetails.getPhone());
        }
        if (employeeDetails.getPassword() != null && !employeeDetails.getPassword().isBlank()) {
            existingEmployee.setPassword(passwordEncoder.encode(employeeDetails.getPassword()));
        }
        existingEmployee.setRole(employeeDetails.getRole());

        return userRepository.save(existingEmployee);
    }

    @Override
    public void deleteEmployee(Long employeeId) throws Exception {

        User employee = userRepository.findById(employeeId).orElseThrow(
                () -> new Exception("Employee not found")
        );

        userRepository.delete(employee);

    }

    @Override
    public List<UserDto> findStoreEmployees(Long storeId, UserRole role) throws Exception {

        Store store = storeRepository.findById(storeId).orElseThrow(
                () -> new Exception("Store not found")
        );

        return userRepository.findByStore(store).stream()
                .filter(user -> role == null || user.getRole() == role
                )
                .map(UserMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public List<UserDto> findBranchEmployees(Long branchId, UserRole role) throws Exception {
        Branch branch = branchRepository.findById(branchId).orElseThrow(
                () -> new Exception("Branch not found")
        );

        return userRepository.findByBranchId(branchId)
                .stream().filter(
                        user -> role == null || user.getRole() == role
                )
                .map(UserMapper::toDto)
                .collect(Collectors.toList());
    }

    private void assertAssignableRole(UserRole role) throws Exception {          // ADDED
        if (role == null
                || role == UserRole.ROLE_ADMIN
                || role == UserRole.ROLE_STORE_ADMIN) {
            throw new Exception("This role cannot be assigned through the employee API");
        }
    }
}
