package com.example.invoicing.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.invoicing.entity.ExpenseRecord;

public interface ExpenseRecordRepository extends JpaRepository<ExpenseRecord, Long> {

    List<ExpenseRecord> findBySpentOnBetweenOrderBySpentOnDescIdDesc(
            LocalDate startDate,
            LocalDate endDate);
}
