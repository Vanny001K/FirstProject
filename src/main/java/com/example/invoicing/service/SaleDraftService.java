package com.example.invoicing.service;

import java.util.List;

import com.example.invoicing.dto.PendingPurchaseItemDTO;
import com.example.invoicing.dto.SaleDraftDTO;
import com.example.invoicing.dto.SaleDraftRequest;

public interface SaleDraftService {

    SaleDraftDTO create(SaleDraftRequest request);

    List<SaleDraftDTO> findAllPending();

    List<SaleDraftDTO> findPendingByCustomerId(Long customerId);

    List<PendingPurchaseItemDTO> findPendingPurchaseItems();

    SaleDraftDTO convertToSale(Long id);

    void delete(Long id);
}
