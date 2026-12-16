
package com.example.invoicing.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.invoicing.dto.SaleListDTO;
import com.example.invoicing.dto.TelegramSaleReportDTO;
import com.example.invoicing.dto.SaleTelegramDTO;
import com.example.invoicing.entity.Sale;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    @Query(value = """
            SELECT i.id AS id,
                   s.id AS saleId,
                   p.name AS productName,
                   s.createdAt AS saleDate,
                   c.name AS customerName,
                   i.qty AS quantity,
                   i.price AS price
            FROM SaleItem i
            JOIN i.sale s
            JOIN s.customer c
            JOIN i.product p
            WHERE p.id = :productId
            ORDER BY s.createdAt DESC, i.id DESC
            """,
            countQuery = """
                    SELECT COUNT(i)
                    FROM SaleItem i
                    WHERE i.product.id = :productId
                    """)
    Page<ProductSaleHistoryProjection> findProductSaleHistory(
            @Param("productId") Long productId,
            Pageable pageable);

    @Query("""
            SELECT i.id AS id,
                   s.id AS saleId,
                   p.name AS productName,
                   s.createdAt AS saleDate,
                   c.name AS customerName,
                   i.qty AS quantity,
                   i.price AS price
            FROM SaleItem i
            JOIN i.sale s
            JOIN s.customer c
            JOIN i.product p
            WHERE p.id = :productId
            ORDER BY s.createdAt ASC, i.id ASC
            """)
    List<ProductSaleHistoryProjection> findProductSalesForCosting(
            @Param("productId") Long productId);

    interface ProductSaleHistoryProjection {
        Long getId();
        Long getSaleId();
        String getProductName();
        LocalDateTime getSaleDate();
        String getCustomerName();
        BigDecimal getQuantity();
        BigDecimal getPrice();
    }

    @Query("""
            SELECT COALESCE(SUM(i.qty), 0) AS totalQuantity,
                   COALESCE(SUM(i.qty * i.price), 0) AS totalRevenue,
                   CASE
                       WHEN COALESCE(SUM(i.qty), 0) = 0 THEN NULL
                       ELSE SUM(i.qty * i.price) / SUM(i.qty)
                   END AS averageUnitPrice
            FROM SaleItem i
            WHERE i.product.id = :productId
            """)
    ProductSaleSummaryProjection summarizeProductSales(
            @Param("productId") Long productId);

    interface ProductSaleSummaryProjection {
        BigDecimal getTotalQuantity();
        BigDecimal getTotalRevenue();
        BigDecimal getAverageUnitPrice();
    }

    @EntityGraph(attributePaths = { "customer", "items", "items.product" })
    @Query("""
            SELECT s FROM Sale s
            WHERE s.customer.id = :customerId
            ORDER BY s.createdAt DESC
            """)
    List<Sale> findByCustomerIdWithDetails(@Param("customerId") Long customerId);

    @Query("""
            SELECT s.id
            FROM Sale s
            WHERE s.customer.id = :customerId
              AND COALESCE(s.debt, COALESCE(s.totalPrice, :zero) - COALESCE(s.paidAmount, :zero)) > 0
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Long> findMostRecentUnpaidSaleIdsByCustomerId(
            @Param("customerId") Long customerId,
            @Param("zero") BigDecimal zero,
            Pageable pageable);

    @EntityGraph(attributePaths = { "items", "items.product" })
    @Query("SELECT s FROM Sale s WHERE s.id = :saleId")
    Optional<Sale> findReminderDetailsById(@Param("saleId") Long saleId);

    @Query(value = """
            SELECT s.id AS id,
                   c.id AS "customerId",
                   c.name AS "customerName",
                   s.total_price AS "totalPrice",
                   COALESCE(s.paid_amount, 0) AS "paidAmount",
                   s.created_at AS "createdAt",
                   COALESCE(s.converted_from_draft, FALSE) AS "convertedFromDraft"
            FROM sales s
            JOIN customers c ON c.id = s.customer_id
            WHERE s.customer_id = :customerId
            ORDER BY s.created_at DESC, s.id DESC
            """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM sales s
                    WHERE s.customer_id = :customerId
                    """,
            nativeQuery = true)
    Page<CustomerSaleHistoryProjection> findCustomerHistoryByCustomerId(
            @Param("customerId") Long customerId,
            Pageable pageable);

    interface CustomerSaleHistoryProjection {
        Long getId();
        Long getCustomerId();
        String getCustomerName();
        BigDecimal getTotalPrice();
        BigDecimal getPaidAmount();
        LocalDateTime getCreatedAt();
        Boolean getConvertedFromDraft();
    }

    @Query(value = """
            SELECT new com.example.invoicing.dto.SaleListDTO(
                s.id,
                c.id,
                c.name,
                s.totalPrice,
                COALESCE(s.paidAmount, 0),
                s.createdAt,
                COALESCE(s.convertedFromDraft, false)
            )
            FROM Sale s
            JOIN s.customer c
            WHERE s.createdAt >= :start
              AND s.createdAt < :end
              AND (:convertedFromDraft IS NULL
                   OR COALESCE(s.convertedFromDraft, false) = :convertedFromDraft)
            """,
            countQuery = """
                    SELECT COUNT(s)
                    FROM Sale s
                    WHERE s.createdAt >= :start
                      AND s.createdAt < :end
                      AND (:convertedFromDraft IS NULL
                           OR COALESCE(s.convertedFromDraft, false) = :convertedFromDraft)
                    """)
    Page<SaleListDTO> findSaleListByDateRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("convertedFromDraft") Boolean convertedFromDraft,
            Pageable pageable);

    @Query("""
            SELECT s.id AS saleId, p.name AS productName
            FROM SaleItem i
            JOIN i.sale s
            JOIN i.product p
            WHERE s.id IN :saleIds
            ORDER BY s.id, i.id
            """)
    List<SaleItemNameProjection> findItemNamesBySaleIds(@Param("saleIds") List<Long> saleIds);

    interface SaleItemNameProjection {
        Long getSaleId();
        String getProductName();
    }

    @Query("""
            SELECT COALESCE(SUM(s.totalPrice), 0)
            FROM Sale s
            WHERE s.createdAt >= :start
              AND s.createdAt < :end
            """)
    BigDecimal sumTotalSalesInDateRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("""
            SELECT COALESCE(SUM(i.qty * COALESCE(p.purchasePrice, 0)), 0)
            FROM SaleItem i
            JOIN i.sale s
            JOIN i.product p
            WHERE s.createdAt >= :start
              AND s.createdAt < :end
            """)
    BigDecimal sumPurchaseCostInDateRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("""
            SELECT COUNT(s)
            FROM Sale s
            WHERE s.createdAt >= :start
              AND s.createdAt < :end
            """)
    long countSalesInDateRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("""
            SELECT COUNT(s)
            FROM Sale s
            WHERE s.createdAt >= :start
              AND s.createdAt < :end
              AND COALESCE(s.convertedFromDraft, false) = false
            """)
    long countNormalSalesInDateRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("""
            SELECT COUNT(s)
            FROM Sale s
            WHERE s.createdAt >= :start
              AND s.createdAt < :end
              AND COALESCE(s.convertedFromDraft, false) = true
            """)
    long countConvertedSalesInDateRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
    @Query("""
        SELECT s
        FROM Sale s
        WHERE s.createdAt >= :start
          AND s.createdAt < :end
    """)
    Page<Sale> findByDateRange(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable pageable
    );

    /* CURRENT MONTH DTO */
    @Query("""
        SELECT new com.example.invoicing.dto.SaleListDTO(
            s.id,
            c.id,
            c.name,
            s.totalPrice,
            COALESCE(s.paidAmount, 0),
            s.createdAt,
            COALESCE(s.convertedFromDraft, false)
        )
        FROM Sale s
        JOIN s.customer c
        WHERE s.createdAt >= :start
          AND s.createdAt < :end
        ORDER BY s.createdAt DESC
    """)
    List<SaleListDTO> findCurrentMonthSales(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    /* TELEGRAM REPORT */
    @Query("""
        SELECT new com.example.invoicing.dto.TelegramSaleReportDTO(
            s.id,
            c.name,
            s.createdAt,
            s.totalPrice,
            COALESCE(s.paidAmount, 0)
        )
        FROM Sale s
        JOIN s.customer c
        WHERE s.createdAt >= :start
          AND s.createdAt < :end
    """)
    List<TelegramSaleReportDTO> findInvoicesForMonth(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("""
        SELECT new com.example.invoicing.dto.SaleTelegramDTO(
            s.id,
            p.name,
            i.qty,
            i.price,
            i.lineTotal
        )
        FROM Sale s
        JOIN s.items i
        JOIN i.product p
        WHERE s.createdAt >= :start
          AND s.createdAt < :end
        ORDER BY s.createdAt DESC, i.id ASC
    """)
    List<SaleTelegramDTO> findInvoiceItemsForMonth(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("""
        SELECT COALESCE(SUM(s.totalPrice), 0),
               COALESCE(SUM(s.paidAmount), 0)
        FROM Sale s
        WHERE s.createdAt >= :start
          AND s.createdAt < :end
    """)
    Object sumTotalsForMonth(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );
}
