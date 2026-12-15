package com.example.invoicing.service;

import com.example.invoicing.dto.CustomerDebtReminderDTO;

public interface CustomerDebtReminderService {
    CustomerDebtReminderDTO getForCustomer(Long customerId);
}
