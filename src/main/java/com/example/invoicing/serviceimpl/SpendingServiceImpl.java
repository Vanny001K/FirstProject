package com.example.invoicing.serviceimpl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.invoicing.dto.SpendingCreateRequest;
import com.example.invoicing.dto.SpendingRecordDTO;
import com.example.invoicing.dto.SpendingRecordDTO.Source;
import com.example.invoicing.dto.SpendingReportDTO;
import com.example.invoicing.entity.ExpenseRecord;
import com.example.invoicing.entity.SpendingCategory;
import com.example.invoicing.repository.ExpenseRecordRepository;
import com.example.invoicing.repository.PurchaseRepository;
import com.example.invoicing.service.SpendingService;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class SpendingServiceImpl implements SpendingService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Phnom_Penh");

    private final ExpenseRecordRepository expenseRecordRepository;
    private final PurchaseRepository purchaseRepository;

    @Override
    public SpendingReportDTO findReport(LocalDate startDate, LocalDate endDate) {
        validateDateRange(startDate, endDate);

        BigDecimal businessTotal = BigDecimal.ZERO;
        BigDecimal personalTotal = BigDecimal.ZERO;
        List<SpendingRecordDTO> records = new ArrayList<>();

        var start = startDate.atStartOfDay(BUSINESS_ZONE);
        var end = endDate.plusDays(1).atStartOfDay(BUSINESS_ZONE);
        for (PurchaseRepository.PurchaseSpendingProjection purchase
                : purchaseRepository.findSpendingByDateRange(start, end)) {
            BigDecimal amount = safeAmount(purchase.getTotalPrice());
            businessTotal = businessTotal.add(amount);
            records.add(new SpendingRecordDTO(
                    "purchase-" + purchase.getId(),
                    purchase.getId(),
                    SpendingCategory.BUSINESS,
                    Source.PURCHASE,
                    purchase.getSupplier() == null || purchase.getSupplier().isBlank()
                            ? "Stock purchase"
                            : purchase.getSupplier(),
                    amount,
                    purchase.getCreatedAt().withZoneSameInstant(BUSINESS_ZONE).toLocalDate(),
                    purchase.getRemark(),
                    false));
        }

        for (ExpenseRecord expense
                : expenseRecordRepository.findBySpentOnBetweenOrderBySpentOnDescIdDesc(startDate, endDate)) {
            if (expense.getCategory() == SpendingCategory.BUSINESS) {
                businessTotal = businessTotal.add(expense.getAmount());
            } else {
                personalTotal = personalTotal.add(expense.getAmount());
            }
            records.add(toDTO(expense));
        }

        records.sort(Comparator.comparing(SpendingRecordDTO::date)
                .thenComparing(SpendingRecordDTO::id)
                .reversed());
        return new SpendingReportDTO(
                startDate,
                endDate,
                businessTotal,
                personalTotal,
                businessTotal.add(personalTotal),
                List.copyOf(records));
    }

    @Override
    public SpendingRecordDTO create(SpendingCreateRequest request) {
        if (request == null || request.category() == null) {
            throw new IllegalArgumentException("A spending category is required");
        }
        if (request.description() == null || request.description().isBlank()) {
            throw new IllegalArgumentException("A spending description is required");
        }
        if (request.description().trim().length() > 160) {
            throw new IllegalArgumentException("Description must be 160 characters or fewer");
        }
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
        if (request.amount().stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Amount supports up to 2 decimal places");
        }
        if (request.date() == null) {
            throw new IllegalArgumentException("A spending date is required");
        }
        if (request.remark() != null && request.remark().length() > 1000) {
            throw new IllegalArgumentException("Remark must be 1000 characters or fewer");
        }

        ExpenseRecord record = new ExpenseRecord();
        record.setCategory(request.category());
        record.setDescription(request.description().trim());
        record.setAmount(request.amount());
        record.setSpentOn(request.date());
        record.setRemark(blankToNull(request.remark()));
        return toDTO(expenseRecordRepository.save(record));
    }

    @Override
    public void deleteManualRecord(Long id) {
        if (!expenseRecordRepository.existsById(id)) {
            throw new IllegalArgumentException("Spending record not found");
        }
        expenseRecordRepository.deleteById(id);
    }

    private static SpendingRecordDTO toDTO(ExpenseRecord record) {
        return new SpendingRecordDTO(
                "expense-" + record.getId(),
                record.getId(),
                record.getCategory(),
                Source.MANUAL,
                record.getDescription(),
                record.getAmount(),
                record.getSpentOn(),
                record.getRemark(),
                true);
    }

    private static void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("A start date and end date are required");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date must not be after end date");
        }
    }

    private static BigDecimal safeAmount(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
