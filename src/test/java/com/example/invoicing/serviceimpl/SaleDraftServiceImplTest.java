package com.example.invoicing.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.invoicing.dto.SaleDraftRequest;
import com.example.invoicing.entity.Customer;
import com.example.invoicing.entity.Product;
import com.example.invoicing.entity.Sale;
import com.example.invoicing.entity.SaleDraft;
import com.example.invoicing.entity.SaleDraftItem;
import com.example.invoicing.repository.ProductRepository;
import com.example.invoicing.repository.SaleDraftRepository;
import com.example.invoicing.service.CustomerService;
import com.example.invoicing.service.SaleService;

@ExtendWith(MockitoExtension.class)
class SaleDraftServiceImplTest {

    @Mock
    private SaleDraftRepository saleDraftRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CustomerService customerService;

    @Mock
    private SaleService saleService;

    @InjectMocks
    private SaleDraftServiceImpl service;

    @Test
    void createAllowsDraftQuantityAboveCurrentStockWithoutChangingInventory() {
        Product product = Product.builder()
                .id(12L)
                .name("Night cream")
                .stock(BigDecimal.ZERO)
                .build();
        Customer customer = new Customer();
        customer.setId(3L);
        customer.setName("Customer");
        when(customerService.findById(3L)).thenReturn(customer);
        when(productRepository.findAllById(List.of(12L))).thenReturn(List.of(product));
        when(saleDraftRepository.save(any(SaleDraft.class))).thenAnswer(invocation -> {
            SaleDraft draft = invocation.getArgument(0);
            draft.setId(8L);
            return draft;
        });

        var result = service.create(new SaleDraftRequest(
                3L,
                "Waiting for delivery",
                List.of(new SaleDraftRequest.Item(
                        12L, new BigDecimal("2"), new BigDecimal("3.50")))));

        assertEquals(new BigDecimal("7.00"), result.totalPrice());
        assertEquals(BigDecimal.ZERO, product.getStock());
        verify(saleService, never()).create(any(Sale.class));
    }

    @Test
    void convertingDraftCreatesFlaggedSaleAndDismissesDraft() {
        Product product = Product.builder()
                .id(12L)
                .name("Night cream")
                .stock(new BigDecimal("2"))
                .build();
        Customer customer = new Customer();
        customer.setId(3L);
        customer.setName("Customer");
        SaleDraftItem item = new SaleDraftItem();
        item.setProduct(product);
        item.setProductName("Night cream");
        item.setQty(new BigDecimal("2"));
        item.setPrice(new BigDecimal("3.50"));
        item.setLineTotal(new BigDecimal("7.00"));
        SaleDraft draft = new SaleDraft();
        draft.setId(8L);
        draft.setCustomer(customer);
        draft.setItems(List.of(item));
        item.setSaleDraft(draft);
        when(saleDraftRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(draft));
        when(saleService.create(any(Sale.class))).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            sale.setId(15L);
            return sale;
        });

        var result = service.convertToSale(8L);

        assertTrue(draft.isConverted());
        assertEquals(15L, result.saleId());
        verify(saleService).create(argThat(sale ->
                sale.isConvertedFromDraft()
                        && sale.getItems().size() == 1
                        && sale.getCustomer().getId().equals(3L)));
    }

    @Test
    void allPendingDraftsAreMappedForTheSalesList() {
        Product product = Product.builder()
                .id(12L)
                .name("Night cream")
                .build();
        SaleDraft draft = draftWithItem(8L, 3L, "Customer", product, "2");
        when(saleDraftRepository.findByConvertedFalseOrderByCreatedAtDesc())
                .thenReturn(List.of(draft));

        var result = service.findAllPending();

        assertEquals(1, result.size());
        assertEquals(8L, result.get(0).id());
        assertEquals(3L, result.get(0).customerId());
        assertEquals("Customer", result.get(0).customerName());
        assertEquals(new BigDecimal("2"), result.get(0).items().get(0).qty());
        assertEquals(new BigDecimal("2"), result.get(0).totalPrice());
        assertEquals(false, result.get(0).converted());
    }

    @Test
    void pendingPurchaseQueueAggregatesDraftDemandAndSubtractsStock() {
        Product product = Product.builder()
                .id(12L)
                .name("Night cream")
                .stock(new BigDecimal("2"))
                .purchasePrice(1.25)
                .build();
        SaleDraft firstDraft = draftWithItem(8L, 3L, "Customer A", product, "2");
        SaleDraft secondDraft = draftWithItem(9L, 4L, "Customer B", product, "3");
        when(saleDraftRepository.findByConvertedFalseOrderByCreatedAtAsc())
                .thenReturn(List.of(firstDraft, secondDraft));

        var result = service.findPendingPurchaseItems();

        assertEquals(1, result.size());
        assertEquals(new BigDecimal("5"), result.get(0).demandQuantity());
        assertEquals(new BigDecimal("3"), result.get(0).quantityToPurchase());
        assertEquals(2, result.get(0).drafts().size());
    }

    @Test
    void pendingPurchaseQueueIncludesAllDraftProductsButOnlyNeedsRestockByDefault() {
        Product stockedProduct = Product.builder()
                .id(12L)
                .name("Night cream")
                .stock(new BigDecimal("5"))
                .build();
        Product outOfStockProduct = Product.builder()
                .id(13L)
                .name("Day cream")
                .stock(BigDecimal.ZERO)
                .build();
        Customer customer = new Customer();
        customer.setId(3L);
        customer.setName("Customer");
        SaleDraft draft = new SaleDraft();
        draft.setId(8L);
        draft.setCustomer(customer);
        SaleDraftItem stockedItem = draftItem(draft, stockedProduct, "2");
        SaleDraftItem outOfStockItem = draftItem(draft, outOfStockProduct, "1");
        draft.setItems(List.of(stockedItem, outOfStockItem));
        when(saleDraftRepository.findByConvertedFalseOrderByCreatedAtAsc()).thenReturn(List.of(draft));

        var result = service.findPendingPurchaseItems();

        assertEquals(2, result.size());
        assertEquals(BigDecimal.ZERO, result.get(0).quantityToPurchase());
        assertEquals(new BigDecimal("1"), result.get(1).quantityToPurchase());
    }

    private static SaleDraft draftWithItem(
            Long draftId,
            Long customerId,
            String customerName,
            Product product,
            String quantity) {
        Customer customer = new Customer();
        customer.setId(customerId);
        customer.setName(customerName);
        SaleDraft draft = new SaleDraft();
        draft.setId(draftId);
        draft.setCustomer(customer);
        SaleDraftItem item = draftItem(draft, product, quantity);
        draft.setItems(List.of(item));
        return draft;
    }

    private static SaleDraftItem draftItem(SaleDraft draft, Product product, String quantity) {
        SaleDraftItem item = new SaleDraftItem();
        item.setSaleDraft(draft);
        item.setProduct(product);
        item.setProductName(product.getName());
        item.setQty(new BigDecimal(quantity));
        item.setPrice(BigDecimal.ONE);
        item.setLineTotal(new BigDecimal(quantity));
        return item;
    }
}
