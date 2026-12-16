package com.example.invoicing.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.invoicing.dto.PendingPurchaseItemDTO;
import com.example.invoicing.dto.SaleDraftDTO;
import com.example.invoicing.dto.SaleDraftRequest;
import com.example.invoicing.service.SaleDraftService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/sale-drafts")
@RequiredArgsConstructor
public class SaleDraftController {

    private final SaleDraftService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SaleDraftDTO create(@RequestBody SaleDraftRequest request) {
        return service.create(request);
    }

    @GetMapping
    public List<SaleDraftDTO> findAllPending() {
        return service.findAllPending();
    }

    @GetMapping("/customer/{customerId}")
    public List<SaleDraftDTO> findPendingByCustomer(@PathVariable Long customerId) {
        return service.findPendingByCustomerId(customerId);
    }

    @GetMapping("/pending-purchase")
    public List<PendingPurchaseItemDTO> findPendingPurchaseItems() {
        return service.findPendingPurchaseItems();
    }

    @PostMapping("/{id}/convert")
    public SaleDraftDTO convertToSale(@PathVariable Long id) {
        return service.convertToSale(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
