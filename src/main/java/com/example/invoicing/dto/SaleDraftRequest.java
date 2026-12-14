package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.util.List;

public record SaleDraftRequest(
        Long customerId,
        String remark,
        List<Item> items
) {
    public record Item(Long productId, BigDecimal qty, BigDecimal price) {
    }
}
