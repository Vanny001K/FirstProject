package com.example.invoicing.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.invoicing.entity.SaleDraft;

import jakarta.persistence.LockModeType;

public interface SaleDraftRepository extends JpaRepository<SaleDraft, Long> {

    @EntityGraph(attributePaths = {"customer", "items", "items.product"})
    List<SaleDraft> findByCustomerIdAndConvertedFalseOrderByCreatedAtDesc(Long customerId);

    @EntityGraph(attributePaths = {"customer", "items", "items.product"})
    List<SaleDraft> findByConvertedFalseOrderByCreatedAtAsc();

    @EntityGraph(attributePaths = {"customer", "items", "items.product"})
    List<SaleDraft> findByConvertedFalseOrderByCreatedAtDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM SaleDraft d WHERE d.id = :id")
    Optional<SaleDraft> findByIdForUpdate(@Param("id") Long id);
}
