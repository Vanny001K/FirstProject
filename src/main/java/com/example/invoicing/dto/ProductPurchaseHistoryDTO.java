package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductPurchaseHistoryDTO(
        Long id,
        Long purchaseId,
        String productName,
        LocalDateTime purchaseDate,
        String supplier,
        BigDecimal quantity,
        BigDecimal purchasePrice,
        Double marketPrice
) {
}
