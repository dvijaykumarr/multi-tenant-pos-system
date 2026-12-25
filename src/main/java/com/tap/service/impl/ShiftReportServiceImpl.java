package com.tap.service.impl;

import com.tap.domain.OrderStatus;
import com.tap.domain.PaymentType;
import com.tap.exceptions.ConflictException;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.mapper.OrderMapper;
import com.tap.mapper.ProductMapper;
import com.tap.mapper.RefundMapper;
import com.tap.mapper.ShiftReportMapper;
import com.tap.modal.*;
import com.tap.payload.dto.ShiftReportDTO;
import com.tap.repository.*;
import com.tap.service.ShiftReportService;
import com.tap.service.TenantAccessService;
import com.tap.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShiftReportServiceImpl implements ShiftReportService {

    private final ShiftReportRepository shiftReportRepository;
    private final UserService userService;
    private final RefundRepository refundRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final TenantAccessService tenantAccessService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShiftReportDTO startShift() throws Exception {
        User currentUser = userService.getCurrentUser();

        Optional<ShiftReport> activeShift = shiftReportRepository
                .findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(currentUser);
        if (activeShift.isPresent()) {
            throw new ConflictException("An active shift is already open. Please end the current shift first.");
        }

        LocalDateTime shiftStart = LocalDateTime.now();
        Branch branch = currentUser.getBranch();

        ShiftReport shiftReport = ShiftReport.builder()
                .cashier(currentUser)
                .shiftStart(shiftStart)
                .branch(branch)
                .build();

        ShiftReport savedReport = shiftReportRepository.save(shiftReport);
        return ShiftReportMapper.toDTO(savedReport);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShiftReportDTO endShift(Long shiftReportId, LocalDateTime shiftEnd) throws Exception {
        User currentUser = userService.getCurrentUser();

        ShiftReport shiftReport = shiftReportRepository
                .findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("No active shift found to close"));

        LocalDateTime effectiveEnd = shiftEnd != null ? shiftEnd : LocalDateTime.now();
        shiftReport.setShiftEnd(effectiveEnd);

        List<Refund> refunds = refundRepository.findByCashierIdAndCreatedAtBetween(
                currentUser.getId(), shiftReport.getShiftStart(), effectiveEnd);
        double totalRefunds = round2(refunds.stream()
                .mapToDouble(refund -> refund.getAmount() != null ? refund.getAmount() : 0.0)
                .sum());

        List<Order> validOrders = filterActiveShiftOrders(
                orderRepository.findByCashierAndCreatedAtBetween(
                        currentUser, shiftReport.getShiftStart(), effectiveEnd));

        double totalSales = round2(validOrders.stream()
                .mapToDouble(order -> order.getTotalAmount() != null ? order.getTotalAmount() : 0.0)
                .sum());
        int totalOrders = validOrders.size();
        double netSales = round2(totalSales - totalRefunds);

        List<PaymentSummary> paymentSummaries = getPaymentSummaries(validOrders, totalSales);
        List<Order> recentOrders = getRecentOrders(validOrders);
        List<Product> topProducts = getTopSellingProducts(validOrders);

        shiftReport.setTotalRefunds(totalRefunds);
        shiftReport.setTotalSales(totalSales);
        shiftReport.setTotalOrders(totalOrders);
        shiftReport.setNetSale(netSales);
        shiftReport.setPaymentSummaries(paymentSummaries);
        shiftReport.setRecentOrders(recentOrders);
        shiftReport.setTopSellingProducts(topProducts);

        ShiftReport savedReport = shiftReportRepository.save(shiftReport);
        ShiftReportDTO dto = ShiftReportMapper.toDTO(savedReport);
        dto.setRefunds(refunds.stream().map(RefundMapper::toDTO).collect(Collectors.toList()));
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftReportDTO getShiftReportById(Long id) throws Exception {
        ShiftReport report = shiftReportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Shift report not found with id " + id));
        tenantAccessService.assertSameBranch(report.getBranch());
        return ShiftReportMapper.toDTO(report);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftReportDTO> getAllShiftReports() {
        Long storeId = tenantAccessService.requireCurrentStoreId();
        return shiftReportRepository.findByBranchStoreId(storeId).stream()
                .map(ShiftReportMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftReportDTO> getShiftReportByBranchId(Long branchId) {
        tenantAccessService.assertSameBranch(branchId);
        return shiftReportRepository.findByBranchId(branchId).stream()
                .map(ShiftReportMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShiftReportDTO> getShiftReportByCashierId(Long cashierId) {
        User cashier = userRepository.findById(cashierId)
                .orElseThrow(() -> new ResourceNotFoundException("Cashier not found with id " + cashierId));
        tenantAccessService.assertCanAccessUser(cashier);
        return shiftReportRepository.findByCashierId(cashierId).stream()
                .map(ShiftReportMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftReportDTO getCurrentShiftProgress(Long cashierId) throws Exception {
        User user = userService.getCurrentUser();
        ShiftReport shiftReport = shiftReportRepository
                .findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(user)
                .orElseThrow(() -> new ResourceNotFoundException("No active shift found for cashier"));

        LocalDateTime now = LocalDateTime.now();

        List<Order> validOrders = filterActiveShiftOrders(
                orderRepository.findByCashierAndCreatedAtBetween(user, shiftReport.getShiftStart(), now));

        List<Refund> refunds = refundRepository.findByCashierIdAndCreatedAtBetween(
                user.getId(), shiftReport.getShiftStart(), now);
        double totalRefunds = round2(refunds.stream()
                .mapToDouble(refund -> refund.getAmount() != null ? refund.getAmount() : 0.0)
                .sum());

        double totalSales = round2(validOrders.stream()
                .mapToDouble(order -> order.getTotalAmount() != null ? order.getTotalAmount() : 0.0)
                .sum());

        int totalOrders = validOrders.size();
        double netSales = round2(totalSales - totalRefunds);

        ShiftReportDTO dto = ShiftReportMapper.toDTO(shiftReport);
        dto.setTotalRefunds(totalRefunds);
        dto.setTotalSales(totalSales);
        dto.setTotalOrders(totalOrders);
        dto.setNetSale(netSales);
        dto.setPaymentSummaries(getPaymentSummaries(validOrders, totalSales));
        dto.setRecentOrders(getRecentOrders(validOrders).stream().map(OrderMapper::toDTO).collect(Collectors.toList()));
        dto.setTopSellingProducts(getTopSellingProducts(validOrders).stream().map(ProductMapper::toDTO).collect(Collectors.toList()));
        dto.setRefunds(refunds.stream().map(RefundMapper::toDTO).collect(Collectors.toList()));
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftReportDTO getShiftReportByCashierAndDate(Long cashierId, LocalDateTime date) throws Exception {
        User cashier = userRepository.findById(cashierId)
                .orElseThrow(() -> new ResourceNotFoundException("Cashier not found with id " + cashierId));
        tenantAccessService.assertCanAccessUser(cashier);

        LocalDateTime start = date.withHour(0).withMinute(0).withSecond(0);
        LocalDateTime end = date.withHour(23).withMinute(59).withSecond(59);

        ShiftReport report = shiftReportRepository
                .findAllByCashierAndShiftStartBetweenOrderByShiftStartDesc(cashier, start, end)
                .stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Shift report not found for cashier"));

        return ShiftReportMapper.toDTO(report);
    }

    private List<Order> filterActiveShiftOrders(List<Order> orders) {
        return orders.stream()
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED && o.getStatus() != OrderStatus.REFUNDED)
                .collect(Collectors.toList());
    }

    private List<PaymentSummary> getPaymentSummaries(List<Order> orders, double totalSales) {
        Map<PaymentType, List<Order>> grouped = orders.stream()
                .collect(Collectors.groupingBy(
                        order -> order.getPaymentType() != null ? order.getPaymentType() : PaymentType.CASH));

        List<PaymentSummary> summaries = new ArrayList<>();
        for (Map.Entry<PaymentType, List<Order>> entry : grouped.entrySet()) {
            double amount = round2(entry.getValue().stream()
                    .mapToDouble(o -> o.getTotalAmount() != null ? o.getTotalAmount() : 0.0)
                    .sum());
            int transactions = entry.getValue().size();
            double percentage = totalSales > 0 ? round2((amount / totalSales) * 100) : 0.0;

            PaymentSummary ps = new PaymentSummary();
            ps.setType(entry.getKey());
            ps.setTotalAmount(amount);
            ps.setTransactionCount(transactions);
            ps.setPercentage(percentage);
            summaries.add(ps);
        }
        return summaries;
    }

    private List<Product> getTopSellingProducts(List<Order> orders) {
        Map<Product, Integer> productSalesMap = new HashMap<>();
        for (Order order : orders) {
            if (order.getItems() == null) continue;
            for (OrderItem item : order.getItems()) {
                Product product = item.getProduct();
                if (product != null && item.getQuantity() != null) {
                    productSalesMap.put(product, productSalesMap.getOrDefault(product, 0) + item.getQuantity());
                }
            }
        }

        return productSalesMap.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .limit(5)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    private List<Order> getRecentOrders(List<Order> orders) {
        return orders.stream()
                .sorted(Comparator.comparing(Order::getCreatedAt).reversed())
                .limit(5)
                .collect(Collectors.toList());
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
