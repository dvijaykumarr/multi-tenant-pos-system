package com.tap.repository;

import com.tap.modal.ShiftReport;
import com.tap.modal.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ShiftReportRepository extends JpaRepository<ShiftReport, Long> {

    List<ShiftReport> findByCashierId(Long id);
    List<ShiftReport> findByBranchId(Long id);
    List<ShiftReport> findByBranchStoreId(Long storeId);

    Optional<ShiftReport> findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(User cashier);

    Optional<ShiftReport> findByCashierAndShiftStartBetween(
            User cashier,
            LocalDateTime start,
            LocalDateTime end
    );

    List<ShiftReport> findAllByCashierAndShiftStartBetweenOrderByShiftStartDesc(
            User cashier,
            LocalDateTime start,
            LocalDateTime end
    );
}
