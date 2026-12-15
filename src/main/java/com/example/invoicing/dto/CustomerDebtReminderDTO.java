package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CustomerDebtReminderDTO(
        Long customerId,
        String customerName,
        BigDecimal totalDebt,
        LocalDateTime lastPaymentDate,
        BigDecimal lastPaymentAmount,
        UnpaidSale latestUnpaidSale
) {
    public record UnpaidSale(
            Long id,
            LocalDateTime createdAt,
            BigDecimal debt,
            List<Item> items
    ) {
    }

    public record Item(
            String productName,
            BigDecimal qty,
            BigDecimal price,
            BigDecimal lineTotal
    ) {
    }
}
