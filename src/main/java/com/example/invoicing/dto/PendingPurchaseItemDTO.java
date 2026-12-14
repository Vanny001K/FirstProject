package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.util.List;

public record PendingPurchaseItemDTO(
        Long productId,
        String productName,
        BigDecimal stock,
        BigDecimal demandQuantity,
        BigDecimal quantityToPurchase,
        BigDecimal purchasePrice,
        List<DraftDemand> drafts
) {
    public record DraftDemand(Long saleDraftId, String customerName, BigDecimal quantity) {
    }
}
