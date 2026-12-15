package com.example.invoicing.repository;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import com.example.invoicing.entity.Purchase;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    @Query("""
        SELECT DISTINCT p
        FROM Purchase p
        LEFT JOIN FETCH p.items i
        LEFT JOIN FETCH i.product
        WHERE p.id = :id
        """)
    Optional<Purchase> findByIdWithDetails(@Param("id") Long id);

    @Query("""
        SELECT DISTINCT p
        FROM Purchase p
        LEFT JOIN FETCH p.items i
        LEFT JOIN FETCH i.product
        WHERE p.createdAt BETWEEN :start AND :end
        ORDER BY p.createdAt DESC
    """)
    List<Purchase> findByDateRangeWithItems(
            @Param("start") ZonedDateTime start,
            @Param("end") ZonedDateTime end
    );

    @Query("""
        SELECT p.id AS id,
               p.supplier AS supplier,
               p.remark AS remark,
               p.totalPrice AS totalPrice,
               p.createdAt AS createdAt
        FROM Purchase p
        WHERE p.createdAt >= :start
          AND p.createdAt < :end
        ORDER BY p.createdAt DESC, p.id DESC
    """)
    List<PurchaseSpendingProjection> findSpendingByDateRange(
            @Param("start") ZonedDateTime start,
            @Param("end") ZonedDateTime end
    );

    interface PurchaseSpendingProjection {
        Long getId();
        String getSupplier();
        String getRemark();
        BigDecimal getTotalPrice();
        ZonedDateTime getCreatedAt();
    }

}
