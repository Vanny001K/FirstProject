package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SaleDraftDTO(
        Long id,
        Long customerId,
        String customerName,
        LocalDateTime createdAt,
        String remark,
        BigDecimal totalPrice,
        boolean converted,
        Long saleId,
        List<Item> items
) {
    public record Item(
            Long productId,
            String productName,
            BigDecimal qty,
            BigDecimal price,
            BigDecimal lineTotal
    ) {
    }
}
