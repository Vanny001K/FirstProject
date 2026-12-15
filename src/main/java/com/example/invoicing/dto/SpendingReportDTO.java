package com.example.invoicing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SpendingReportDTO(
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal businessTotal,
        BigDecimal personalTotal,
        BigDecimal combinedTotal,
        List<SpendingRecordDTO> records
) {
}
