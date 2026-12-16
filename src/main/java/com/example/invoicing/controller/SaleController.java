package com.example.invoicing.controller;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.invoicing.dto.CustomerSaleHistoryDTO;
import com.example.invoicing.dto.ProductSaleHistoryDTO;
import com.example.invoicing.dto.SaleDateRangeSummaryDTO;
import com.example.invoicing.dto.SaleDTO;
import com.example.invoicing.dto.SaleListDTO;
import com.example.invoicing.entity.Sale;
import com.example.invoicing.service.SaleService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/sales")
@RequiredArgsConstructor
public class SaleController {

    private final SaleService service;

    /* ================= BASIC ================= */

    @PostMapping
    public ResponseEntity<Sale> create(@RequestBody Sale data) {
        return ResponseEntity.ok(service.create(data));
    }

    @GetMapping
    public ResponseEntity<Page<Sale>> findAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ResponseEntity.ok(service.findAll(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SaleDTO> findById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getSaleDetailsById(id));
    }

    @GetMapping("/products/{productId}/history")
    public ResponseEntity<Page<ProductSaleHistoryDTO>> findProductHistory(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 50));
        return ResponseEntity.ok(service.findProductSaleHistoryByProductId(productId, pageable));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Sale> update(@PathVariable Long id, @RequestBody Sale data) {
        return ResponseEntity.ok(service.update(id, data));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    /* ================= DATE RANGE (🔥 FIXED) ================= */

    @GetMapping("/by-date/summary")
    public ResponseEntity<SaleDateRangeSummaryDTO> getSalesSummaryByDate(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return ResponseEntity.ok(
                service.getSalesSummaryForDateRange(
                        LocalDate.parse(startDate),
                        LocalDate.parse(endDate)));
    }

    @GetMapping("/by-date/list")
    public ResponseEntity<Page<CustomerSaleHistoryDTO>> getSaleListByDateRange(
            @RequestParam String startDate,
            @RequestParam String endDate,
            @RequestParam(required = false) Boolean convertedFromDraft,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 50),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return ResponseEntity.ok(service.findSaleListByDateRange(
                LocalDate.parse(startDate),
                LocalDate.parse(endDate),
                convertedFromDraft,
                pageable));
    }

    @GetMapping("/by-date")
    public ResponseEntity<Page<SaleDTO>> getSalesByDateRange(
            @RequestParam String startDate,
            @RequestParam String endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {

        LocalDate start = LocalDate.parse(startDate);
        LocalDate end = LocalDate.parse(endDate);

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());

        return ResponseEntity.ok(
                service.getSalesByDateRange(start, end, pageable)
        );
    }

    /* ================= CURRENT MONTH ================= */

    @GetMapping("/current-month")
    public ResponseEntity<Page<Sale>> getSaleCurrentMonth(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ResponseEntity.ok(service.getSaleCurrentMonth(pageable));
    }

    @GetMapping("/current-month-dto")
    public ResponseEntity<java.util.List<SaleListDTO>> getSaleCurrentMonthDTO() {
        return ResponseEntity.ok(service.findCurrentMonthSales());
    }
}