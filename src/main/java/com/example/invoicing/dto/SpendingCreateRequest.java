package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.example.invoicing.entity.SpendingCategory;

public record SpendingCreateRequest(
        SpendingCategory category,
        String description,
        BigDecimal amount,
        LocalDate date,
        String remark
) {
}
