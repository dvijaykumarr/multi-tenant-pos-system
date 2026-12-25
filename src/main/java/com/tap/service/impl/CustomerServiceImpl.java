package com.tap.service.impl;

import com.tap.exceptions.ResourceNotFoundException;
import com.tap.modal.Customer;
import com.tap.modal.Store;
import com.tap.repository.CustomerRepository;
import com.tap.service.CustomerService;
import com.tap.service.TenantAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final TenantAccessService tenantAccessService;

    @Override
    public Customer createCustomer(Customer customer) {
        Store store = tenantAccessService.requireCurrentStore();
        customer.setStore(store);
        if (customer.getLoyaltyPoints() == null || customer.getLoyaltyPoints() < 0) {
            customer.setLoyaltyPoints(0);
        }
        return customerRepository.save(customer);
    }

    @Override
    public Customer updateCustomer(Long id, Customer customer) throws Exception {
        Customer customerToUpdate = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));

        tenantAccessService.assertSameStore(customerToUpdate.getStore());

        customerToUpdate.setFullName(customer.getFullName());
        customerToUpdate.setEmail(customer.getEmail());
        customerToUpdate.setPhone(customer.getPhone());
        if (customer.getLoyaltyPoints() != null && customer.getLoyaltyPoints() >= 0) {
            customerToUpdate.setLoyaltyPoints(customer.getLoyaltyPoints());
        }

        return customerRepository.save(customerToUpdate);
    }

    @Override
    public void deleteCustomer(Long id) throws Exception {
        Customer customerToDelete = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));

        tenantAccessService.assertSameStore(customerToDelete.getStore());
        customerRepository.delete(customerToDelete);
    }

    @Override
    public Customer getCustomer(Long id) throws Exception {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        tenantAccessService.assertSameStore(customer.getStore());
        return customer;
    }

    @Override
    public List<Customer> getAllCustomers() throws Exception {
        Long storeId = tenantAccessService.requireCurrentStoreId();
        return customerRepository.findByStoreId(storeId);
    }

    @Override
    public List<Customer> searchCustomers(String keyword) throws Exception {
        Long storeId = tenantAccessService.requireCurrentStoreId();
        return customerRepository.searchByStoreIdAndKeyword(storeId, keyword == null ? "" : keyword);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Customer addLoyaltyPoints(Long id, int points) throws Exception {
        if (points <= 0) {
            throw new IllegalArgumentException("Points must be greater than zero");
        }
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        tenantAccessService.assertSameStore(customer.getStore());

        int currentPoints = customer.getLoyaltyPoints() != null ? customer.getLoyaltyPoints() : 0;
        customer.setLoyaltyPoints(currentPoints + points);
        return customerRepository.save(customer);
    }
}
