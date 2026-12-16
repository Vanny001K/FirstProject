package com.example.invoicing.service;

import com.example.invoicing.entity.Purchase;
import com.example.invoicing.dto.PurchaseSummaryDTO;
import com.example.invoicing.dto.ProductPurchaseHistoryDTO;

import java.util.List;
import com.example.invoicing.dto.ItemDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
public interface PurchaseService {

    Purchase create(Purchase data);

    Purchase update(Long id, Purchase data);

    void delete(Long id);

    Purchase findById(Long id);

    List<Purchase> findAll();

    PurchaseSummaryDTO findSummaryById(Long id);

    List<PurchaseSummaryDTO> findAllSummaries();

    List<PurchaseSummaryDTO> findSummariesByMonthYear(int month, int year);

    Page<ItemDTO> findItemSummariesByPurchaseId(Long purchaseId, Pageable pageable);

    Page<ProductPurchaseHistoryDTO> findProductPurchaseHistoryByProductId(
            Long productId,
            Pageable pageable);
}
