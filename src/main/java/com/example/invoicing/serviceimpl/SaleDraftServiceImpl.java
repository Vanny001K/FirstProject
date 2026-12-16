package com.example.invoicing.serviceimpl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.example.invoicing.dto.PendingPurchaseItemDTO;
import com.example.invoicing.dto.SaleDraftDTO;
import com.example.invoicing.dto.SaleDraftRequest;
import com.example.invoicing.entity.Product;
import com.example.invoicing.entity.Sale;
import com.example.invoicing.entity.SaleDraft;
import com.example.invoicing.entity.SaleDraftItem;
import com.example.invoicing.entity.SaleItem;
import com.example.invoicing.repository.ProductRepository;
import com.example.invoicing.repository.SaleDraftRepository;
import com.example.invoicing.service.CustomerService;
import com.example.invoicing.service.SaleDraftService;
import com.example.invoicing.service.SaleService;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class SaleDraftServiceImpl implements SaleDraftService {

    private final SaleDraftRepository saleDraftRepository;
    private final ProductRepository productRepository;
    private final CustomerService customerService;
    private final SaleService saleService;

    @Override
    public SaleDraftDTO create(SaleDraftRequest request) {
        if (request.customerId() == null) {
            throw new IllegalArgumentException("A customer is required");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new IllegalArgumentException("A sale draft must have at least one item");
        }

        List<Long> productIds = request.items().stream()
                .map(item -> {
                    if (item == null || item.productId() == null) {
                        throw new IllegalArgumentException("Each item must reference a product");
                    }
                    validateItem(item.qty(), item.price());
                    return item.productId();
                })
                .distinct()
                .toList();
        Map<Long, Product> products = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, product -> product));
        if (products.size() != productIds.size()) {
            throw new IllegalArgumentException("A selected product was not found");
        }

        SaleDraft draft = new SaleDraft();
        draft.setCustomer(customerService.findById(request.customerId()));
        draft.setRemark(request.remark());
        List<SaleDraftItem> items = new ArrayList<>();
        for (SaleDraftRequest.Item requestedItem : request.items()) {
            Product product = products.get(requestedItem.productId());
            SaleDraftItem item = new SaleDraftItem();
            item.setSaleDraft(draft);
            item.setProduct(product);
            item.setProductName(product.getName());
            item.setQty(requestedItem.qty());
            item.setPrice(requestedItem.price());
            item.setLineTotal(requestedItem.qty().multiply(requestedItem.price()));
            items.add(item);
        }
        draft.setItems(items);
        return toDTO(saleDraftRepository.save(draft));
    }

    @Override
    public List<SaleDraftDTO> findPendingByCustomerId(Long customerId) {
        return saleDraftRepository.findByCustomerIdAndConvertedFalseOrderByCreatedAtDesc(customerId)
                .stream()
                .map(this::toDTO)
                .toList();
    }

    @Override
    public List<SaleDraftDTO> findAllPending() {
        return saleDraftRepository.findByConvertedFalseOrderByCreatedAtDesc()
                .stream()
                .map(this::toDTO)
                .toList();
    }

    @Override
    public List<PendingPurchaseItemDTO> findPendingPurchaseItems() {
        Map<Long, ProductDemand> demandByProductId = new LinkedHashMap<>();
        for (SaleDraft draft : saleDraftRepository.findByConvertedFalseOrderByCreatedAtAsc()) {
            Map<Long, BigDecimal> quantitiesByProduct = new LinkedHashMap<>();
            Map<Long, Product> productsById = new LinkedHashMap<>();
            for (SaleDraftItem item : draft.getItems()) {
                Long productId = item.getProduct().getId();
                quantitiesByProduct.merge(productId, item.getQty(), BigDecimal::add);
                productsById.putIfAbsent(productId, item.getProduct());
            }
            quantitiesByProduct.forEach((productId, quantity) -> {
                Product product = productsById.get(productId);
                demandByProductId.computeIfAbsent(productId, ignored -> new ProductDemand(product))
                        .addDraft(draft.getId(), draft.getCustomer().getName(), quantity);
            });
        }

        return demandByProductId.values().stream()
                .map(ProductDemand::toDTO)
                .toList();
    }

    @Override
    public SaleDraftDTO convertToSale(Long id) {
        SaleDraft draft = saleDraftRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Sale draft not found"));
        if (draft.isConverted()) {
            throw new IllegalStateException("Sale draft has already been converted");
        }

        Sale sale = new Sale();
        sale.setCustomer(draft.getCustomer());
        sale.setPaidAmount(BigDecimal.ZERO);
        sale.setRemark(draft.getRemark());
        sale.setConvertedFromDraft(true);
        sale.setItems(draft.getItems().stream().map(draftItem -> {
            SaleItem item = new SaleItem();
            item.setProduct(draftItem.getProduct());
            item.setQty(draftItem.getQty());
            item.setPrice(draftItem.getPrice());
            return item;
        }).collect(Collectors.toCollection(ArrayList::new)));

        Sale savedSale = saleService.create(sale);
        draft.setConverted(true);
        draft.setConvertedSale(savedSale);
        return toDTO(draft);
    }

    @Override
    public void delete(Long id) {
        SaleDraft draft = saleDraftRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Sale draft not found"));
        if (draft.isConverted()) {
            throw new IllegalStateException("A converted sale draft cannot be deleted");
        }
        saleDraftRepository.delete(draft);
    }

    private static void validateItem(BigDecimal quantity, BigDecimal price) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new IllegalArgumentException("Each draft item must have a positive quantity");
        }
        if (quantity.stripTrailingZeros().scale() > 6) {
            throw new IllegalArgumentException("Quantity supports up to 6 decimal places");
        }
        if (price == null || price.signum() < 0) {
            throw new IllegalArgumentException("Each draft item must have a valid price");
        }
    }

    private SaleDraftDTO toDTO(SaleDraft draft) {
        List<SaleDraftDTO.Item> items = draft.getItems().stream()
                .map(item -> new SaleDraftDTO.Item(
                        item.getProduct().getId(),
                        item.getProductName(),
                        item.getQty(),
                        item.getPrice(),
                        item.getLineTotal()))
                .toList();
        return new SaleDraftDTO(
                draft.getId(),
                draft.getCustomer().getId(),
                draft.getCustomer().getName(),
                draft.getCreatedAt(),
                draft.getRemark(),
                draft.getTotalPrice(),
                draft.isConverted(),
                draft.getConvertedSale() == null ? null : draft.getConvertedSale().getId(),
                items);
    }

    private static BigDecimal safeStock(Product product) {
        return product.getStock() == null ? BigDecimal.ZERO : product.getStock();
    }

    private static final class ProductDemand {
        private final Product product;
        private BigDecimal demandQuantity = BigDecimal.ZERO;
        private final List<PendingPurchaseItemDTO.DraftDemand> drafts = new ArrayList<>();

        private ProductDemand(Product product) {
            this.product = product;
        }

        private void addDraft(Long draftId, String customerName, BigDecimal quantity) {
            demandQuantity = demandQuantity.add(quantity);
            drafts.add(new PendingPurchaseItemDTO.DraftDemand(draftId, customerName, quantity));
        }

        private PendingPurchaseItemDTO toDTO() {
            BigDecimal stock = safeStock(product);
            BigDecimal price = product.getPurchasePrice() == null
                    ? BigDecimal.ZERO
                    : BigDecimal.valueOf(product.getPurchasePrice());
            return new PendingPurchaseItemDTO(
                    product.getId(),
                    product.getName(),
                    stock,
                    demandQuantity,
                    demandQuantity.subtract(stock).max(BigDecimal.ZERO),
                    price,
                    List.copyOf(drafts));
        }
    }
}
