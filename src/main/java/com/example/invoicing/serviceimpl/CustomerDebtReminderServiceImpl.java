package com.example.invoicing.serviceimpl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.invoicing.dto.CustomerDebtReminderDTO;
import com.example.invoicing.entity.Payment;
import com.example.invoicing.entity.Sale;
import com.example.invoicing.repository.CustomerRepository;
import com.example.invoicing.repository.PaymentRepository;
import com.example.invoicing.repository.SaleRepository;
import com.example.invoicing.service.CustomerDebtReminderService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerDebtReminderServiceImpl implements CustomerDebtReminderService {

    private final CustomerRepository customerRepository;
    private final SaleRepository saleRepository;
    private final PaymentRepository paymentRepository;

    @Override
    public CustomerDebtReminderDTO getForCustomer(Long customerId) {
        var customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found"));
        Payment lastPayment = paymentRepository
                .findFirstByCustomerIdOrderByPaymentDateDescIdDesc(customerId)
                .orElse(null);
        Optional<Long> unpaidSaleId = saleRepository
                .findMostRecentUnpaidSaleIdsByCustomerId(
                        customerId,
                        BigDecimal.ZERO,
                        PageRequest.of(0, 1))
                .stream()
                .findFirst();
        CustomerDebtReminderDTO.UnpaidSale latestUnpaidSale = unpaidSaleId
                .map(saleId -> saleRepository.findReminderDetailsById(saleId)
                        .map(this::toUnpaidSale)
                        .orElseThrow(() -> new IllegalStateException("Sale not found")))
                .orElse(null);

        return new CustomerDebtReminderDTO(
                customer.getId(),
                customer.getName(),
                safe(customer.getTotalDebt()),
                lastPayment == null ? null : lastPayment.getPaymentDate(),
                lastPayment == null ? null : safe(lastPayment.getAmount()),
                latestUnpaidSale);
    }

    private CustomerDebtReminderDTO.UnpaidSale toUnpaidSale(Sale sale) {
        List<CustomerDebtReminderDTO.Item> items = sale.getItems() == null
                ? List.of()
                : sale.getItems().stream()
                        .map(item -> new CustomerDebtReminderDTO.Item(
                                item.getProduct() == null ? "ផលិតផល" : item.getProduct().getName(),
                                safe(item.getQty()),
                                safe(item.getPrice()),
                                item.getLineTotal() == null
                                        ? safe(item.getQty()).multiply(safe(item.getPrice()))
                                        : item.getLineTotal()))
                        .toList();

        BigDecimal debt = sale.getDebt() == null
                ? safe(sale.getTotalPrice()).subtract(safe(sale.getPaidAmount()))
                : sale.getDebt();
        return new CustomerDebtReminderDTO.UnpaidSale(
                sale.getId(),
                sale.getCreatedAt(),
                debt.max(BigDecimal.ZERO),
                items);
    }

    private static BigDecimal safe(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }
}
