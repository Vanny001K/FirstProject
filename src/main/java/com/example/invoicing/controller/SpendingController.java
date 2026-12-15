package com.example.invoicing.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.invoicing.dto.SpendingCreateRequest;
import com.example.invoicing.dto.SpendingRecordDTO;
import com.example.invoicing.dto.SpendingReportDTO;
import com.example.invoicing.service.SpendingService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/spending")
@RequiredArgsConstructor
public class SpendingController {

    private final SpendingService spendingService;

    @GetMapping
    public SpendingReportDTO findReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return spendingService.findReport(startDate, endDate);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SpendingRecordDTO create(@RequestBody SpendingCreateRequest request) {
        return spendingService.create(request);
    }

    @DeleteMapping("/manual/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteManualRecord(@PathVariable Long id) {
        spendingService.deleteManualRecord(id);
    }
}
