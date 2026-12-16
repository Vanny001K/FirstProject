package com.example.invoicing.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.example.invoicing.dto.CustomerSaleHistoryDTO;
import com.example.invoicing.dto.ProductSaleHistoryDTO;
import com.example.invoicing.dto.SaleDTO;
import com.example.invoicing.dto.SaleDateRangeSummaryDTO;
import com.example.invoicing.dto.SaleListDTO;
import com.example.invoicing.entity.Sale;

public interface SaleService {

    /* BASIC */
    Page<Sale> findAll(Pageable pageable);
    Sale findById(Long id);
    SaleDTO getSaleDetailsById(Long id);

    Sale create(Sale sale);
    Sale update(Long id, Sale sale);
    void delete(Long id);

    List<SaleDTO> findSaleByCustomerId(Long customerId);
    Page<CustomerSaleHistoryDTO> findSaleHistoryByCustomerId(Long customerId, Pageable pageable);
    Page<ProductSaleHistoryDTO> findProductSaleHistoryByProductId(Long productId, Pageable pageable);
    Page<CustomerSaleHistoryDTO> findSaleListByDateRange(
            LocalDate startDate,
            LocalDate endDate,
            Boolean convertedFromDraft,
            Pageable pageable);

    /* DATE FILTER */
    Page<SaleDTO> getSalesByDateRange(
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
    );

    SaleDateRangeSummaryDTO getSalesSummaryForDateRange(LocalDate startDate, LocalDate endDate);

    /* MONTH */
    Page<Sale> getSaleCurrentMonth(Pageable pageable);
    List<SaleListDTO> findCurrentMonthSales();
}