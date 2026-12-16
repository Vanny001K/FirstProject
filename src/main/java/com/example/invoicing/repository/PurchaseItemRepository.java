package com.example.invoicing.repository;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;

import com.example.invoicing.entity.PurchaseItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseItemRepository extends JpaRepository <PurchaseItem, Long> {

    Page<PurchaseItem> findByPurchaseId(Long purchaseId, Pageable pageable);

    @Query(value = """
            SELECT i.id AS id,
                   p.id AS purchaseId,
                   product.name AS productName,
                   p.createdAt AS purchaseDate,
                   p.supplier AS supplier,
                   i.quantity AS quantity,
                   i.price AS purchasePrice,
                   product.price AS marketPrice
            FROM PurchaseItem i
            JOIN i.purchase p
            JOIN i.product product
            WHERE product.id = :productId
            ORDER BY p.createdAt DESC, p.id DESC, i.id DESC
            """,
            countQuery = """
                    SELECT COUNT(i)
                    FROM PurchaseItem i
                    WHERE i.product.id = :productId
                    """)
    Page<ProductPurchaseHistoryProjection> findProductPurchaseHistory(
            @Param("productId") Long productId,
            Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(i.quantity), 0) AS totalQuantity,
                   COALESCE(SUM(i.quantity * i.price), 0) AS totalCost,
                   CASE
                       WHEN COALESCE(SUM(i.quantity), 0) = 0 THEN NULL
                       ELSE SUM(i.quantity * i.price) / SUM(i.quantity)
                   END AS averageUnitPrice
            FROM PurchaseItem i
            WHERE i.product.id = :productId
            """)
    ProductPurchaseSummaryProjection summarizeProductPurchases(
            @Param("productId") Long productId);

    interface ProductPurchaseHistoryProjection {
        Long getId();
        Long getPurchaseId();
        String getProductName();
        ZonedDateTime getPurchaseDate();
        String getSupplier();
        BigDecimal getQuantity();
        BigDecimal getPurchasePrice();
        Double getMarketPrice();
    }

    interface ProductPurchaseSummaryProjection {
        BigDecimal getTotalQuantity();
        BigDecimal getTotalCost();
        BigDecimal getAverageUnitPrice();
    }

    @Query("""
            SELECT i.id AS id,
                   i.product.id AS productId,
                   i.quantity AS quantity,
                   i.price AS price,
                   p.createdAt AS purchasedAt
            FROM PurchaseItem i
            JOIN i.purchase p
            WHERE i.product.id = :productId
            ORDER BY p.createdAt ASC, i.id ASC
            """)
    List<ProductPurchaseCostProjection> findProductPurchaseCosts(
            @Param("productId") Long productId);

    @Query("""
            SELECT i.id AS id,
                   i.product.id AS productId,
                   i.quantity AS quantity,
                   i.price AS price,
                   p.createdAt AS purchasedAt
            FROM PurchaseItem i
            JOIN i.purchase p
            ORDER BY i.product.id ASC, p.createdAt ASC, i.id ASC
            """)
    List<ProductPurchaseCostProjection> findAllProductPurchaseCosts();

    interface ProductPurchaseCostProjection {
        Long getId();
        Long getProductId();
        BigDecimal getQuantity();
        BigDecimal getPrice();
        ZonedDateTime getPurchasedAt();
    }
}
