package com.example.invoicing.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import com.example.invoicing.dto.ItemDTO;
import com.example.invoicing.dto.ProductPurchaseHistoryDTO;
import com.example.invoicing.dto.PurchaseCreateRequest;
import com.example.invoicing.dto.PurchaseSummaryDTO;
import com.example.invoicing.entity.Product;
import com.example.invoicing.entity.Purchase;
import com.example.invoicing.entity.PurchaseItem;
import com.example.invoicing.service.PurchaseService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/purchases")
@RequiredArgsConstructor
public class PurchaseController {

    private final PurchaseService service;

    // ===============================
    // Create
    // ===============================
    @PostMapping
    public PurchaseSummaryDTO create(@RequestBody PurchaseCreateRequest request) {
        Purchase data = new Purchase();
        data.setSupplier(request.supplier());
        data.setRemark(request.remark());
        data.setCreatedAt(request.createdAt());
        data.setFromSaleDrafts(Boolean.TRUE.equals(request.fromSaleDrafts()));
        if (request.items() != null) {
            List<PurchaseItem> items = request.items().stream()
                    .map(item -> {
                        if (item == null) {
                            throw new IllegalArgumentException("Purchase items cannot be empty");
                        }
                        PurchaseItem purchaseItem = new PurchaseItem();
                        Long productId = item.resolvedProductId();
                        if (productId != null) {
                            purchaseItem.setProduct(Product.builder().id(productId).build());
                        }
                        purchaseItem.setQuantity(item.quantity());
                        purchaseItem.setPrice(item.price());
                        return purchaseItem;
                    })
                    .collect(Collectors.toCollection(ArrayList::new));
            data.setItems(items);
        }
        Purchase created = service.create(data);
        return service.findSummaryById(created.getId());
    }

    // ===============================
    // Find All
    // ===============================
    @GetMapping
    public List<PurchaseSummaryDTO> findAll() {
        return service.findAllSummaries();
    }

    // ===============================
    // Find By Id
    // ===============================
    @GetMapping("/{id}")
    public PurchaseSummaryDTO findById(@PathVariable Long id) {
        return service.findSummaryById(id);
    }

    @GetMapping("/products/{productId}/history")
    public Page<ProductPurchaseHistoryDTO> findProductHistory(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int clampedSize = Math.max(1, Math.min(size, 50));
        return service.findProductPurchaseHistoryByProductId(
                productId,
                PageRequest.of(Math.max(page, 0), clampedSize));
    }

    // ===============================
    // Filter By Month / Year
    // Pattern:
    // /api/purchases/filter?month=12&year=2025
    // ===============================
    @GetMapping("/filter")
    public List<PurchaseSummaryDTO> findByMonthYear(
            @RequestParam int month,
            @RequestParam int year
    ) {
        return service.findSummariesByMonthYear(month, year);
    }

    // ===============================
    // Update
    // ===============================
    @PutMapping("/{id}")
    public PurchaseSummaryDTO update(
            @PathVariable Long id,
            @RequestBody Purchase data
    ) {
        Purchase updated = service.update(id, data);
        return service.findSummaryById(updated.getId());
    }

    // ===============================
    // Delete
    // ===============================
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    // ===============================
    // Pagination for Items
    // Pattern:
    // /api/purchases/{id}/items?page=0&size=10
    // ===============================
    @GetMapping("/{id}/items")
    public Page<ItemDTO> findItemsByPurchaseId(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int clampedSize = Math.max(1, Math.min(size, 100));
        return service.findItemSummariesByPurchaseId(
                id,
                PageRequest.of(page, clampedSize)
        );
    }
}
