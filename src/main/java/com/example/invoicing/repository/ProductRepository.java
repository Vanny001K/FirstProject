package com.example.invoicing.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.invoicing.dto.ProductListDTO;
import com.example.invoicing.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query("""
            SELECT new com.example.invoicing.dto.ProductListDTO(
                p.id, p.name, p.productColor, p.productType, p.remark, p.alternativeNames,
                p.price, p.purchasePrice, p.stock
            )
            FROM Product p
            ORDER BY p.name ASC
            """)
    List<ProductListDTO> findAllListProjection();

    @Query("""
            SELECT new com.example.invoicing.dto.ProductListDTO(
                p.id, p.name, p.productColor, p.productType, p.remark, p.alternativeNames,
                p.price, p.purchasePrice, p.stock
            )
            FROM Product p
            WHERE p.id = :id
            """)
    Optional<ProductListDTO> findListProjectionById(@Param("id") Long id);

    @Query("""
            SELECT new com.example.invoicing.dto.ProductListDTO(
                p.id, p.name, p.productColor, p.productType, p.remark, p.alternativeNames,
                p.price, p.purchasePrice, p.stock
            )
            FROM Product p
            WHERE (:search IS NULL OR :search = ''
                OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(p.alternativeNames, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(p.productType) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<ProductListDTO> pageAllListProjection(@Param("search") String search, Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(COALESCE(p.price, 0.0) * COALESCE(p.stock, 0)), 0.0)
            FROM Product p
            """)
    Double sumCurrentStockSalesEstimate();

    @Query("""
            SELECT p.id AS id, p.stock AS stock
            FROM Product p
            """)
    List<ProductStockProjection> findStocksForValuation();

    interface ProductStockProjection {
        Long getId();
        java.math.BigDecimal getStock();
    }
}
