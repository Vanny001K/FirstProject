package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CustomerSaleHistoryDTO(
        Long id,
        Long customerId,
        String customerName,
        BigDecimal totalPrice,
        LocalDateTime createdAt,
        boolean convertedFromDraft,
        List<String> itemNames
) {
}
