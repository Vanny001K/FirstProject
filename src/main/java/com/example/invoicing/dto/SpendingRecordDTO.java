package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.example.invoicing.entity.SpendingCategory;

public record SpendingRecordDTO(
        String id,
        Long sourceId,
        SpendingCategory category,
        Source source,
        String description,
        BigDecimal amount,
        LocalDate date,
        String remark,
        boolean editable
) {
    public enum Source {
        PURCHASE,
        MANUAL
    }
}
