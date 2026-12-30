package com.tap.service.impl;

import com.tap.domain.UserRole;
import com.tap.mapper.ProductMapper;
import com.tap.modal.Order;
import com.tap.payload.dto.CategorySalesDTO;
import com.tap.payload.storeAnalytics.*;
import com.tap.repository.*;
import com.tap.service.StoreAnalyticsService;
import com.tap.service.TenantAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StoreAnalyticsServiceImpl implements StoreAnalyticsService {

    private final BranchRepository branchRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final RefundRepository refundRepository;
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final TenantAccessService tenantAccessService;

    private Long resolveAndAssertStoreAdminId(Long id) {
        tenantAccessService.assertSameStoreAdmin(id);
        if (id == null) {
            return null;
        }
        return userRepository.findById(id)
                .filter(u -> u.getStore() != null && u.getStore().getStoreAdmin() != null)
                .map(u -> u.getStore().getStoreAdmin().getId())
                .orElse(id);
    }

    @Override
    public StoreOverviewDTO getSToreOverview(Long storeAdminId) {
        Long resolvedAdminId = resolveAndAssertStoreAdminId(storeAdminId);

        List<UserRole> roles = new ArrayList<>();
        roles.add(UserRole.ROLE_STORE_MANAGER);
        roles.add(UserRole.ROLE_BRANCH_CASHIER);
        roles.add(UserRole.ROLE_BRANCH_MANAGER);
        roles.add(UserRole.ROLE_STORE_ADMIN);
        List<String> topBranches = branchRepository.findTopBranchBySales(resolvedAdminId);
        return StoreOverviewDTO.builder()
                .totalBranches(branchRepository.countByStoreAdminId(resolvedAdminId))
                .totalSales(orderRepository.sumTotalSalesByStoreAdmin(resolvedAdminId).orElse(Double.valueOf(0)))
                .totalOrders(orderRepository.countByStoreAdminId(resolvedAdminId))
                .totalEmployees(userRepository.countByStoreAdminIdAndRoles(resolvedAdminId, roles))
                .totalCustomers(customerRepository.countByStoreAdminId(resolvedAdminId))
                .totalRefunds(refundRepository.countByStoreAdminId(resolvedAdminId))
                .totalProducts(productRepository.countByStoreAdminId(resolvedAdminId))
                .topBranchName(topBranches != null && !topBranches.isEmpty() ? topBranches.get(0) : null)
                .build();
    }

    @Override
    public TimeSeriesDataDTO getSalesTrends(Long storeAdminId, String period) {
        Long resolvedAdminId = resolveAndAssertStoreAdminId(storeAdminId);
        String normalized = period != null ? period.toLowerCase() : "daily";
        List<TimeSeriesPointDTO> points;
        if ("monthly".equals(normalized)) {
            points = getMonthlySalesGraphInternal(resolvedAdminId);
        } else if ("weekly".equals(normalized)) {
            LocalDateTime end = LocalDateTime.now();
            LocalDateTime start = end.minusDays(29);
            List<Order> orders = orderRepository.findAllByStoreAdminAndCreatedAtBetween(resolvedAdminId, start, end);
            Map<java.time.LocalDate, Double> grouped = orders.stream()
                    .collect(Collectors.groupingBy(
                            order -> order.getCreatedAt().toLocalDate()
                                    .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)),
                            Collectors.summingDouble(o -> o.getTotalAmount() != null ? o.getTotalAmount() : 0.0)
                    ));
            points = grouped.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(e -> new TimeSeriesPointDTO(e.getKey().atStartOfDay(), e.getValue()))
                    .collect(Collectors.toList());
        } else {
            points = getDailySalesGraphInternal(resolvedAdminId);
        }

        return TimeSeriesDataDTO.builder()
                .points(points)
                .period(normalized)
                .build();
    }

    @Override
    public List<TimeSeriesPointDTO> getMonthlySalesGraph(Long storeAdminId) {
        return getMonthlySalesGraphInternal(resolveAndAssertStoreAdminId(storeAdminId));
    }

    private List<TimeSeriesPointDTO> getMonthlySalesGraphInternal(Long resolvedAdminId) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(365);

        List<Order> orders = orderRepository.findAllByStoreAdminAndCreatedAtBetween(resolvedAdminId, start, end);

        Map<YearMonth, Double> grouped = orders.stream()
                .collect(Collectors.groupingBy(
                        order -> YearMonth.from(order.getCreatedAt()),
                        Collectors.summingDouble(order ->
                                order.getTotalAmount() != null ? order.getTotalAmount().doubleValue() : 0.0
                        )
                ));

        return grouped.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new TimeSeriesPointDTO(
                        entry.getKey().atDay(1).atStartOfDay(),
                        entry.getValue()
                ))
                .collect(Collectors.toList());
    }

    @Override
    public List<TimeSeriesPointDTO> getDailySalesGraph(Long storeAdminId) {
        return getDailySalesGraphInternal(resolveAndAssertStoreAdminId(storeAdminId));
    }

    private List<TimeSeriesPointDTO> getDailySalesGraphInternal(Long resolvedAdminId) {
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(6).toLocalDate().atStartOfDay();
        List<Order> orders = orderRepository.findAllByStoreAdminAndCreatedAtBetween(resolvedAdminId, start, end);
        Map<java.time.LocalDate, Double> grouped = orders.stream()
                .collect(Collectors.groupingBy(
                        order -> order.getCreatedAt().toLocalDate(),
                        Collectors.summingDouble(order ->
                                order.getTotalAmount() != null ? order.getTotalAmount() : 0.0)
                ));
        return grouped.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new TimeSeriesPointDTO(entry.getKey().atStartOfDay(), entry.getValue()))
                .collect(Collectors.toList());
    }

    @Override
    public List<PaymentInsightDTO> getSalesByPaymentMethod(Long storeAdminID) {
        return orderRepository.getSalesByPaymentMethod(resolveAndAssertStoreAdminId(storeAdminID));
    }

    @Override
    public List<BranchSalesDTO> getSalesByBranch(Long storeAdminId) {
        return orderRepository.getSalesByBranch(resolveAndAssertStoreAdminId(storeAdminId));
    }

    @Override
    public List<CategorySalesDTO> getSalesByCategory(Long storeAdminId) {
        return productRepository.getSalesGroupedByCategory(resolveAndAssertStoreAdminId(storeAdminId));
    }

    @Override
    public List<PaymentInsightDTO> getPaymentBreakdown(Long storeAdminId) {
        return orderRepository.getSalesByPaymentMethod(resolveAndAssertStoreAdminId(storeAdminId));
    }

    @Override
    public List<PaymentInsightDTO> getPaymentBreakDown(Long storeAdminId) {
        return orderRepository.getSalesByPaymentMethod(resolveAndAssertStoreAdminId(storeAdminId));
    }

    @Override
    public BranchPerformanceDTO getBranchPerformance(Long storeAdminId) {
        Long resolvedAdminId = resolveAndAssertStoreAdminId(storeAdminId);
        List<String> topBranches = branchRepository.findTopBranchBySales(resolvedAdminId);
        return BranchPerformanceDTO.builder()
                .branchSales(orderRepository.getSalesByBranch(resolvedAdminId))
                .newBranchesThisMonth(branchRepository.countNewBranchesThisMonth(resolvedAdminId))
                .topBranch(topBranches != null && !topBranches.isEmpty() ? topBranches.get(0) : null)
                .build();
    }

    @Override
    public StoreAlertDTO getStoreAlert(Long storeAdminId) {
        Long resolvedAdminId = resolveAndAssertStoreAdminId(storeAdminId);
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);

        return StoreAlertDTO.builder()
                .lowStockAlerts(productRepository.findLowStockProducts(resolvedAdminId).stream()
                        .map(ProductMapper::toDTO)
                        .collect(Collectors.toList()))
                .noSalesToday(branchRepository.findBranchesWithNoSalesToday(resolvedAdminId))
                .refundSpikeAlerts(refundRepository.findRefundSpikes(resolvedAdminId))
                .inactiveCashiers(userRepository.findInactiveCashiers(resolvedAdminId, sevenDaysAgo))
                .build();
    }
}
