package com.example.invoicing.serviceimpl;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.example.invoicing.dto.ItemDTO;
import com.example.invoicing.dto.ProductPurchaseHistoryDTO;
import com.example.invoicing.dto.PurchaseSummaryDTO;
import com.example.invoicing.entity.Product;
import com.example.invoicing.entity.Purchase;
import com.example.invoicing.entity.PurchaseItem;
import com.example.invoicing.mapper.PurchaseMapper;
import com.example.invoicing.repository.ProductRepository;
import com.example.invoicing.repository.PurchaseItemRepository;
import com.example.invoicing.repository.PurchaseRepository;
import com.example.invoicing.service.PurchaseService;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class PurchaseServiceImpl implements PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final ProductRepository productRepository;
    private final PurchaseItemRepository purchaseItemRepository;

    // =========================
    // FIND
    // =========================

    @Override
    public List<Purchase> findAll() {
        return purchaseRepository.findAll();
    }

    @Override
    public Purchase findById(Long id) {
        return purchaseRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new RuntimeException("Purchase not found"));
    }

    // =========================
    // CREATE (Batch optimized)
    // =========================

    @Override
    public Purchase create(Purchase purchase) {

        if (purchase.getItems() == null || purchase.getItems().isEmpty()) {
            throw new IllegalArgumentException("Purchase must have at least one line item");
        }

        if (purchase.getCreatedAt() == null) {
            purchase.setCreatedAt(ZonedDateTime.now(ZoneId.of("Asia/Phnom_Penh")));
        }

        BigDecimal total = BigDecimal.ZERO;
        Map<Long, Product> productsToSave = new LinkedHashMap<>();
        Map<Long, Product> productsById = loadProducts(purchase.getItems());

        for (PurchaseItem item : purchase.getItems()) {

            if (item.getProduct() == null || item.getProduct().getId() == null) {
                throw new IllegalArgumentException("Each line item must reference a product id");
            }
            BigDecimal quantity = item.getQuantity();
            if (quantity == null || quantity.signum() <= 0) {
                throw new IllegalArgumentException("Each line item must have a positive quantity");
            }
            validateQuantityScale(quantity);
            if (item.getPrice() == null || item.getPrice().signum() < 0) {
                throw new IllegalArgumentException("Each line item must have a valid price");
            }

            Product product = productsById.get(item.getProduct().getId());

            product.setPurchasePrice(item.getPrice().doubleValue());
            product.setStock(safeStock(product).add(quantity));

            productsToSave.put(product.getId(), product);

            BigDecimal lineTotal = item.getPrice()
                    .multiply(quantity);

            item.setLineTotal(lineTotal);
            item.setPurchase(purchase);
            item.setProduct(product);

            total = total.add(lineTotal);
        }

        productRepository.saveAll(productsToSave.values());

        purchase.setTotalPrice(total);

        return purchaseRepository.save(purchase);
    }

    // =========================
    // UPDATE (Stock safe)
    // =========================

    @Override
    public Purchase update(Long id, Purchase data) {

        Purchase old = findById(id);

        if (data.getItems() == null || data.getItems().isEmpty()) {
            throw new IllegalArgumentException("Purchase must have at least one line item");
        }

        Map<Long, Product> productsToSave = new LinkedHashMap<>();

        // revert stock from old lines
        for (PurchaseItem oldItem : old.getItems()) {
            Product p = oldItem.getProduct();
            BigDecimal reverted = safeStock(p).subtract(oldItem.getQuantity());
            if (reverted.signum() < 0) {
                throw new IllegalStateException(
                        "Cannot update purchase: stock for '" + p.getName() + "' would become negative.");
            }
            p.setStock(reverted);
            productsToSave.put(p.getId(), p);
        }

        old.getItems().clear();

        BigDecimal newTotal = BigDecimal.ZERO;
        Map<Long, Product> productsById = loadProducts(data.getItems());

        for (PurchaseItem newItem : data.getItems()) {

            if (newItem.getProduct() == null || newItem.getProduct().getId() == null) {
                throw new IllegalArgumentException("Each line item must reference a product id");
            }
            BigDecimal quantity = newItem.getQuantity();
            if (quantity == null || quantity.signum() <= 0) {
                throw new IllegalArgumentException("Each line item must have a positive quantity");
            }
            validateQuantityScale(quantity);
            if (newItem.getPrice() == null || newItem.getPrice().signum() < 0) {
                throw new IllegalArgumentException("Each line item must have a valid price");
            }

            Product p = productsById.get(newItem.getProduct().getId());

            p.setPurchasePrice(newItem.getPrice().doubleValue());
            p.setStock(safeStock(p).add(quantity));
            productsToSave.put(p.getId(), p);

            BigDecimal lineTotal = newItem.getPrice()
                    .multiply(quantity);

            newItem.setLineTotal(lineTotal);
            newItem.setPurchase(old);
            newItem.setProduct(p);

            old.getItems().add(newItem);

            newTotal = newTotal.add(lineTotal);
        }

        productRepository.saveAll(productsToSave.values());

        old.setSupplier(data.getSupplier());
        old.setRemark(data.getRemark());
        old.setCreatedAt(
                data.getCreatedAt() != null
                        ? data.getCreatedAt()
                        : old.getCreatedAt()
        );
        old.setTotalPrice(newTotal);

        return purchaseRepository.save(old);
    }

    // =========================
    // DELETE
    // =========================

    @Override
    public void delete(Long id) {

        Purchase purchase = findById(id);

        Map<Long, Product> productsToSave = new LinkedHashMap<>();

        for (PurchaseItem item : purchase.getItems()) {
            Product p = item.getProduct();

            BigDecimal newStock = safeStock(p).subtract(item.getQuantity());
            if (newStock.signum() < 0) {
                throw new IllegalStateException(
                        "Cannot delete purchase because product '"
                                + p.getName() + "' would have negative stock."
                );
            }

            p.setStock(newStock);
            productsToSave.put(p.getId(), p);
        }

        productRepository.saveAll(productsToSave.values());

        purchaseRepository.delete(purchase);
    }

    // =========================
    // DTO Methods
    // =========================

    @Override
    public PurchaseSummaryDTO findSummaryById(Long id) {
        return PurchaseMapper.toSummaryDTO(findById(id));
    }

    @Override
    public List<PurchaseSummaryDTO> findAllSummaries() {
        return purchaseRepository.findAll()
                .stream()
                .map(PurchaseMapper::toSummaryDTO)
                .toList();
    }

    @Override
    public List<PurchaseSummaryDTO> findSummariesByMonthYear(int month, int year) {

        ZonedDateTime start = ZonedDateTime.of(
                year, month, 1, 0, 0, 0, 0,
                ZoneId.systemDefault()
        );

        ZonedDateTime end = start.plusMonths(1).minusNanos(1);

        return purchaseRepository
                .findByDateRangeWithItems(start, end)
                .stream()
                .map(PurchaseMapper::toSummaryDTO)
                .toList();
    }

    @Override
    public Page<ItemDTO> findItemSummariesByPurchaseId(
            Long purchaseId,
            Pageable pageable
    ) {
        return purchaseItemRepository
                .findByPurchaseId(purchaseId, pageable)
                .map(PurchaseMapper::toItemDTO);
    }

    @Override
    public Page<ProductPurchaseHistoryDTO> findProductPurchaseHistoryByProductId(
            Long productId,
            Pageable pageable) {
        return purchaseItemRepository.findProductPurchaseHistory(productId, pageable)
                .map(item -> new ProductPurchaseHistoryDTO(
                        item.getId(),
                        item.getPurchaseId(),
                        item.getProductName(),
                        item.getPurchaseDate() == null
                                ? null
                                : item.getPurchaseDate().toLocalDateTime(),
                        item.getSupplier(),
                        item.getQuantity(),
                        item.getPurchasePrice(),
                        item.getMarketPrice()));
    }

    private Map<Long, Product> loadProducts(List<PurchaseItem> items) {
        List<Long> productIds = items.stream()
                .map(item -> {
                    if (item.getProduct() == null || item.getProduct().getId() == null) {
                        throw new IllegalArgumentException("Each line item must reference a product id");
                    }
                    return item.getProduct().getId();
                })
                .distinct()
                .toList();

        Map<Long, Product> productsById = new LinkedHashMap<>();
        productRepository.findAllById(productIds)
                .forEach(product -> productsById.put(product.getId(), product));

        if (productsById.size() != productIds.size()) {
            throw new IllegalArgumentException("A selected product was not found");
        }
        return productsById;
    }

    private BigDecimal safeStock(Product product) {
        return product.getStock() == null ? BigDecimal.ZERO : product.getStock();
    }

    private void validateQuantityScale(BigDecimal quantity) {
        if (quantity.stripTrailingZeros().scale() > 6) {
            throw new IllegalArgumentException("Quantity supports up to 6 decimal places");
        }
    }
}
