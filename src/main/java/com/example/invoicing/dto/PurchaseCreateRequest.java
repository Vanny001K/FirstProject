package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;

public record PurchaseCreateRequest(
        String supplier,
        String remark,
        ZonedDateTime createdAt,
        Boolean fromSaleDrafts,
        List<Item> items
) {
    public record Item(
            Long productId,
            ProductReference product,
            BigDecimal quantity,
            BigDecimal price
    ) {
        public Long resolvedProductId() {
            return productId != null ? productId : product == null ? null : product.id();
        }
    }

    public record ProductReference(Long id) {
    }
}
