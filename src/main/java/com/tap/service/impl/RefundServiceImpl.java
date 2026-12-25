package com.tap.service.impl;

import com.tap.domain.OrderStatus;
import com.tap.domain.PaymentType;
import com.tap.exceptions.ConflictException;
import com.tap.exceptions.ResourceNotFoundException;
import com.tap.mapper.RefundMapper;
import com.tap.modal.*;
import com.tap.payload.dto.RefundDTO;
import com.tap.repository.InventoryRepository;
import com.tap.repository.OrderRepository;
import com.tap.repository.RefundRepository;
import com.tap.repository.ShiftReportRepository;
import com.tap.repository.UserRepository;
import com.tap.service.RefundService;
import com.tap.service.TenantAccessService;
import com.tap.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RefundServiceImpl implements RefundService {

    private final UserService userService;
    private final OrderRepository orderRepository;
    private final RefundRepository refundRepository;
    private final ShiftReportRepository shiftReportRepository;
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;
    private final TenantAccessService tenantAccessService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RefundDTO createRefund(RefundDTO refund) throws Exception {
        User cashier = userService.getCurrentUser();

        Order order = orderRepository.findByIdForUpdate(refund.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id " + refund.getOrderId()));

        Branch branch = order.getBranch();
        if (branch != null) {
            tenantAccessService.assertSameBranch(branch);
        }

        if (order.getStatus() == OrderStatus.REFUNDED) {
            throw new ConflictException("Order #" + order.getId() + " has already been refunded");
        }
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.PENDING) {
            throw new ConflictException("Cannot refund an order with status " + order.getStatus());
        }

        double orderTotal = order.getTotalAmount() != null ? order.getTotalAmount() : 0.0;
        double alreadyRefunded = refundRepository.findByOrderId(order.getId()).stream()
                .mapToDouble(r -> r.getAmount() != null ? r.getAmount() : 0.0)
                .sum();
        double remainingRefundable = round2(Math.max(0.0, orderTotal - alreadyRefunded));

        if (remainingRefundable <= 0.0) {
            throw new ConflictException("Order #" + order.getId() + " has already been fully refunded");
        }

        double amount = refund.getAmount() != null ? round2(refund.getAmount()) : remainingRefundable;
        if (amount <= 0.0 || amount > remainingRefundable + 0.001) {
            throw new IllegalArgumentException(
                    "Refund amount must be greater than 0 and at most " + remainingRefundable);
        }

        PaymentType paymentType = refund.getPaymentType() != null ? refund.getPaymentType() : order.getPaymentType();
        ShiftReport activeShift = shiftReportRepository
                .findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(cashier)
                .orElse(null);

        Refund createdRefund = Refund.builder()
                .order(order)
                .cashier(cashier)
                .branch(branch)
                .shiftReport(activeShift)
                .reason(refund.getReason())
                .amount(amount)
                .paymentType(paymentType)
                .createdAt(refund.getCreatedAt())
                .build();
        Refund savedRefund = refundRepository.save(createdRefund);

        boolean isFullRefund = (alreadyRefunded + amount) >= (orderTotal - 0.01);
        if (isFullRefund) {
            if (branch != null && order.getItems() != null) {
                Map<Long, Integer> qtyByProductId = new TreeMap<>();
                for (OrderItem item : order.getItems()) {
                    if (item.getProduct() != null && item.getQuantity() != null && item.getQuantity() > 0) {
                        qtyByProductId.merge(item.getProduct().getId(), item.getQuantity(), Integer::sum);
                    }
                }
                for (Map.Entry<Long, Integer> entry : qtyByProductId.entrySet()) {
                    inventoryRepository
                            .findAllForUpdateByProductIdAndBranchId(entry.getKey(), branch.getId())
                            .stream()
                            .findFirst()
                            .ifPresent(inv -> {
                                int current = inv.getQuantity() != null ? inv.getQuantity() : 0;
                                inv.setQuantity(current + entry.getValue());
                                inventoryRepository.save(inv);
                            });
                }
            }
            order.setStatus(OrderStatus.REFUNDED);
            orderRepository.save(order);
        }

        return RefundMapper.toDTO(savedRefund);
    }

    @Override
    public List<RefundDTO> getAllRefunds() throws Exception {
        Long storeId = tenantAccessService.requireCurrentStoreId();
        return refundRepository.findByOrderBranchStoreId(storeId).stream()
                .map(RefundMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<RefundDTO> getRefundByCashier(Long cashierId) throws Exception {
        User cashier = userRepository.findById(cashierId)
                .orElseThrow(() -> new ResourceNotFoundException("Cashier not found with id " + cashierId));
        tenantAccessService.assertCanAccessUser(cashier);
        return refundRepository.findByCashierId(cashierId).stream()
                .map(RefundMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<RefundDTO> getRefundByShiftReport(Long shiftReportId) throws Exception {
        ShiftReport shiftReport = shiftReportRepository.findById(shiftReportId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift report not found with id " + shiftReportId));
        tenantAccessService.assertSameBranch(shiftReport.getBranch());
        return refundRepository.findByShiftReportId(shiftReportId).stream()
                .map(RefundMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<RefundDTO> getRefundByCashierIdAndDateRange(
            Long cashierId,
            LocalDateTime startDate,
            LocalDateTime endDate
    ) throws Exception {
        User cashier = userRepository.findById(cashierId)
                .orElseThrow(() -> new ResourceNotFoundException("Cashier not found with id " + cashierId));
        tenantAccessService.assertCanAccessUser(cashier);
        return refundRepository.findByCashierIdAndCreatedAtBetween(cashierId, startDate, endDate).stream()
                .map(RefundMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<RefundDTO> getRefundByBranch(Long branchId) throws Exception {
        tenantAccessService.assertSameBranch(branchId);
        return refundRepository.findByBranchId(branchId).stream()
                .map(RefundMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    public RefundDTO getRefundByID(Long refundId) throws Exception {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund not found"));
        Branch branch = refund.getBranch() != null
                ? refund.getBranch()
                : (refund.getOrder() != null ? refund.getOrder().getBranch() : null);
        tenantAccessService.assertSameBranch(branch);
        return RefundMapper.toDTO(refund);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRefund(Long refundId) throws Exception {
        this.getRefundByID(refundId);
        refundRepository.deleteById(refundId);
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
