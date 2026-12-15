package com.example.invoicing.service;

import java.time.LocalDate;

import com.example.invoicing.dto.SpendingCreateRequest;
import com.example.invoicing.dto.SpendingRecordDTO;
import com.example.invoicing.dto.SpendingReportDTO;

public interface SpendingService {

    SpendingReportDTO findReport(LocalDate startDate, LocalDate endDate);

    SpendingRecordDTO create(SpendingCreateRequest request);

    void deleteManualRecord(Long id);
}
