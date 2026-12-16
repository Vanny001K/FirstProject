package com.example.invoicing.dto;

import java.math.BigDecimal;

public record ProductHistorySummaryDTO(
        BigDecimal totalSoldQuantity,
        BigDecimal totalSalesAmount,
        BigDecimal averagePurchasePrice,
        BigDecimal averageSalePrice,
        BigDecimal averageProfitPerUnit
) {
}
