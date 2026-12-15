package com.example.invoicing.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.invoicing.dto.SpendingCreateRequest;
import com.example.invoicing.entity.ExpenseRecord;
import com.example.invoicing.entity.SpendingCategory;
import com.example.invoicing.repository.ExpenseRecordRepository;
import com.example.invoicing.repository.PurchaseRepository;

@ExtendWith(MockitoExtension.class)
class SpendingServiceImplTest {

    @Mock
    private ExpenseRecordRepository expenseRecordRepository;

    @Mock
    private PurchaseRepository purchaseRepository;

    @InjectMocks
    private SpendingServiceImpl service;

    @Test
    void reportCombinesPurchaseAndManualBusinessSpendSeparatelyFromPersonalSpend() {
        LocalDate startDate = LocalDate.of(2026, 12, 1);
        LocalDate endDate = LocalDate.of(2026, 12, 15);
        PurchaseRepository.PurchaseSpendingProjection purchase = mock(
                PurchaseRepository.PurchaseSpendingProjection.class);
        when(purchase.getId()).thenReturn(10L);
        when(purchase.getSupplier()).thenReturn("Supplier");
        when(purchase.getRemark()).thenReturn("Stock");
        when(purchase.getTotalPrice()).thenReturn(new BigDecimal("10.00"));
        when(purchase.getCreatedAt()).thenReturn(
                ZonedDateTime.of(2026, 12, 3, 10, 0, 0, 0, ZoneId.of("Asia/Phnom_Penh")));
        when(purchaseRepository.findSpendingByDateRange(
                startDate.atStartOfDay(ZoneId.of("Asia/Phnom_Penh")),
                endDate.plusDays(1).atStartOfDay(ZoneId.of("Asia/Phnom_Penh"))))
                .thenReturn(List.of(purchase));

        ExpenseRecord business = expense(1L, SpendingCategory.BUSINESS, "Delivery", "2.50");
        ExpenseRecord personal = expense(2L, SpendingCategory.PERSONAL, "Lunch", "3.00");
        when(expenseRecordRepository.findBySpentOnBetweenOrderBySpentOnDescIdDesc(startDate, endDate))
                .thenReturn(List.of(business, personal));

        var report = service.findReport(startDate, endDate);

        assertEquals(new BigDecimal("12.50"), report.businessTotal());
        assertEquals(new BigDecimal("3.00"), report.personalTotal());
        assertEquals(new BigDecimal("15.50"), report.combinedTotal());
        assertEquals(3, report.records().size());
        assertEquals(startDate, report.startDate());
        verify(purchaseRepository).findSpendingByDateRange(
                startDate.atStartOfDay(ZoneId.of("Asia/Phnom_Penh")),
                endDate.plusDays(1).atStartOfDay(ZoneId.of("Asia/Phnom_Penh")));
    }

    @Test
    void createRejectsAmountsWithMoreThanTwoDecimalPlaces() {
        SpendingCreateRequest request = new SpendingCreateRequest(
                SpendingCategory.PERSONAL,
                "Lunch",
                new BigDecimal("1.234"),
                LocalDate.of(2026, 12, 15),
                null);

        assertThrows(IllegalArgumentException.class, () -> service.create(request));
    }

    private static ExpenseRecord expense(
            Long id,
            SpendingCategory category,
            String description,
            String amount) {
        ExpenseRecord record = new ExpenseRecord();
        record.setId(id);
        record.setCategory(category);
        record.setDescription(description);
        record.setAmount(new BigDecimal(amount));
        record.setSpentOn(LocalDate.of(2026, 12, 5));
        record.setCreatedAt(LocalDateTime.of(2026, 12, 5, 12, 0));
        return record;
    }
}
