package com.example.invoicing.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.invoicing.entity.Product;
import com.example.invoicing.entity.Purchase;
import com.example.invoicing.entity.PurchaseItem;
import com.example.invoicing.repository.ProductRepository;
import com.example.invoicing.repository.PurchaseItemRepository;
import com.example.invoicing.repository.PurchaseRepository;

@ExtendWith(MockitoExtension.class)
class PurchaseServiceImplTest {

    @Mock
    private PurchaseRepository purchaseRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private PurchaseItemRepository purchaseItemRepository;

    @InjectMocks
    private PurchaseServiceImpl service;

    @Test
    void createLoadsEachDistinctProductWithOneRepositoryCall() {
        Product product = Product.builder()
                .id(21L)
                .stock(new BigDecimal("0.5"))
                .build();
        when(productRepository.findAllById(List.of(21L))).thenReturn(List.of(product));

        PurchaseItem firstItem = purchaseItem(21L);
        PurchaseItem secondItem = purchaseItem(21L);
        firstItem.setQuantity(new BigDecimal("0.1"));
        secondItem.setQuantity(new BigDecimal("0.15"));
        Purchase purchase = new Purchase();
        purchase.setItems(List.of(firstItem, secondItem));
        when(purchaseRepository.save(purchase)).thenReturn(purchase);

        service.create(purchase);

        verify(productRepository).findAllById(List.of(21L));
        verify(productRepository, never()).findById(anyLong());
        assertEquals(0, product.getStock().compareTo(new BigDecimal("0.75")));
    }

    @Test
    void createsOneInvoiceForMultipleItemsAndUpdatesEachProductPurchasePrice() {
        Product firstProduct = Product.builder().id(21L).stock(BigDecimal.ZERO).build();
        Product secondProduct = Product.builder().id(22L).stock(BigDecimal.ZERO).build();
        Product thirdProduct = Product.builder().id(23L).stock(BigDecimal.ZERO).build();
        when(productRepository.findAllById(List.of(21L, 22L, 23L)))
                .thenReturn(List.of(firstProduct, secondProduct, thirdProduct));
        when(purchaseRepository.save(any(Purchase.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Purchase purchase = new Purchase();
        PurchaseItem firstItem = purchaseItem(21L);
        firstItem.setPrice(new BigDecimal("2.50"));
        PurchaseItem secondItem = purchaseItem(22L);
        secondItem.setPrice(new BigDecimal("4.50"));
        PurchaseItem thirdItem = purchaseItem(23L);
        thirdItem.setPrice(new BigDecimal("2.20"));
        purchase.setItems(List.of(firstItem, secondItem, thirdItem));

        service.create(purchase);

        verify(purchaseRepository, times(1)).save(purchase);
        assertEquals(3, purchase.getItems().size());
        assertEquals(new BigDecimal("9.20"), purchase.getTotalPrice());
        assertEquals(2.50, firstProduct.getPurchasePrice(), 0.001);
        assertEquals(4.50, secondProduct.getPurchasePrice(), 0.001);
        assertEquals(2.20, thirdProduct.getPurchasePrice(), 0.001);
        assertEquals(BigDecimal.ONE, firstProduct.getStock());
        assertEquals(BigDecimal.ONE, secondProduct.getStock());
        assertEquals(BigDecimal.ONE, thirdProduct.getStock());
    }

    @Test
    void updateAndDeletePreserveFractionalStock() {
        Product product = Product.builder()
                .id(21L)
                .stock(new BigDecimal("0.75"))
                .build();
        Purchase oldPurchase = new Purchase();
        oldPurchase.setId(50L);
        PurchaseItem oldItem = purchaseItem(21L);
        oldItem.setQuantity(new BigDecimal("0.25"));
        oldItem.setProduct(product);
        oldItem.setPurchase(oldPurchase);
        oldPurchase.setItems(new ArrayList<>(List.of(oldItem)));

        Purchase newData = new Purchase();
        PurchaseItem newItem = purchaseItem(21L);
        newItem.setQuantity(new BigDecimal("0.375"));
        newData.setItems(List.of(newItem));

        when(purchaseRepository.findByIdWithDetails(50L))
                .thenReturn(Optional.of(oldPurchase), Optional.of(oldPurchase));
        when(productRepository.findAllById(List.of(21L))).thenReturn(List.of(product));
        when(purchaseRepository.save(oldPurchase)).thenReturn(oldPurchase);

        service.update(50L, newData);
        assertEquals(0, product.getStock().compareTo(new BigDecimal("0.875")));

        service.delete(50L);
        assertEquals(0, product.getStock().compareTo(new BigDecimal("0.5")));
    }

    private static PurchaseItem purchaseItem(Long productId) {
        PurchaseItem item = new PurchaseItem();
        item.setProduct(Product.builder().id(productId).build());
        item.setQuantity(BigDecimal.ONE);
        item.setPrice(BigDecimal.TEN);
        return item;
    }
}
