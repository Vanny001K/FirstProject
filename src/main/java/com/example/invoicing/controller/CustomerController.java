package com.example.invoicing.controller;

import com.example.invoicing.dto.PaymentDTO;
import com.example.invoicing.dto.CustomerSaleHistoryDTO;
import com.example.invoicing.dto.CustomerDebtReminderDTO;
import com.example.invoicing.dto.SaleDTO;
import com.example.invoicing.entity.Customer;
import com.example.invoicing.entity.Payment;
import com.example.invoicing.entity.Sale;
import com.example.invoicing.service.CustomerService;
import com.example.invoicing.service.CustomerDebtReminderService;
import com.example.invoicing.service.PaymentService;
import com.example.invoicing.service.SaleService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private SaleService saleService;

    @Autowired
    private CustomerDebtReminderService customerDebtReminderService;

    // -------------------- Customer CRUD --------------------

    @PostMapping
    public ResponseEntity<Customer> create(@RequestBody Customer data) {
        return ResponseEntity.ok(customerService.create(data));
    }

    @GetMapping
    public ResponseEntity<List<Customer>> findAll() {
        return ResponseEntity.ok(customerService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Customer> findById(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Customer> update(@PathVariable Long id, @RequestBody Customer data) {
        return ResponseEntity.ok(customerService.update(id, data));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        customerService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // -------------------- New Endpoints --------------------

    // Get all payments by customerId
    @GetMapping("/{id}/payments")
    public ResponseEntity<List<PaymentDTO>> findPaymentsByCustomer(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.findByCustomerId(id));
    }

    @GetMapping("/{id}/payments/history")
    public ResponseEntity<Page<PaymentDTO>> findPaymentHistoryByCustomer(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = historyPage(page, size, "paymentDate");
        return ResponseEntity.ok(paymentService.findPaymentHistoryByCustomerId(id, pageable));
    }

    @GetMapping("/{id}/sales")
    public ResponseEntity<List<SaleDTO>> findSalesByCustomer(@PathVariable Long id) {
        return ResponseEntity.ok(saleService.findSaleByCustomerId(id));
    }

    @GetMapping("/{id}/debt-reminder")
    public ResponseEntity<CustomerDebtReminderDTO> findDebtReminder(@PathVariable Long id) {
        return ResponseEntity.ok(customerDebtReminderService.getForCustomer(id));
    }

    @GetMapping("/{id}/sales/history")
    public ResponseEntity<Page<CustomerSaleHistoryDTO>> findSaleHistoryByCustomer(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 50));
        return ResponseEntity.ok(saleService.findSaleHistoryByCustomerId(id, pageable));
    }

    private static Pageable historyPage(int page, int size, String sortProperty) {
        return PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 50),
                Sort.by(Sort.Order.desc(sortProperty), Sort.Order.desc("id")));
    }

}
