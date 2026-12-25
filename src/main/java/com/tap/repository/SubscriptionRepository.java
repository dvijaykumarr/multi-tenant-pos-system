package com.tap.repository;

import com.tap.modal.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    List<Subscription> findByStoreIdOrderByCreatedAtDesc(Long storeId);
    List<Subscription> findByStoreIdAndStatus(Long storeId, String status);
    List<Subscription> findByStatusOrderByCreatedAtDesc(String status);
    List<Subscription> findByEndDateBetween(LocalDate start, LocalDate end);
    long countByStatus(String status);
    boolean existsByPlanId(Long planId);
}
