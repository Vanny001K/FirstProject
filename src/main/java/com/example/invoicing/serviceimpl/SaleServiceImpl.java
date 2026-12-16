package com.example.invoicing.serviceimpl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.example.invoicing.dto.CustomerSaleHistoryDTO;
import com.example.invoicing.dto.ProductSaleHistoryDTO;
import com.example.invoicing.dto.SaleDTO;
import com.example.invoicing.dto.SaleDTO.SaleItemDTO;
import com.example.invoicing.dto.SaleDateRangeSummaryDTO;
import com.example.invoicing.dto.SaleListDTO;
import com.example.invoicing.entity.Payment;
import com.example.invoicing.entity.Product;
import com.example.invoicing.entity.Sale;
import com.example.invoicing.entity.SaleItem;
import com.example.invoicing.repository.PaymentRepository;
import com.example.invoicing.repository.ProductRepository;
import com.example.invoicing.repository.PurchaseItemRepository;
import com.example.invoicing.repository.SaleRepository;
import com.example.invoicing.service.CustomerService;
import com.example.invoicing.service.SaleService;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class SaleServiceImpl implements SaleService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final PurchaseItemRepository purchaseItemRepository;
    private final PaymentRepository paymentRepository;
    private final CustomerService customerService;

    private static final ZoneId CAMBODIA_ZONE = ZoneId.of("Asia/Phnom_Penh");

    /* =====================================================
       BASIC
    ===================================================== */

    @Override
    public Page<Sale> findAll(Pageable pageable) {
        return saleRepository.findAll(pageable);
    }

    @Override
    public Sale findById(Long id) {
        return saleRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Sale not found"));
    }

    @Override
    public SaleDTO getSaleDetailsById(Long id) {
        return mapToDTO(findById(id));
    }

    /* =====================================================
       DATE FILTER
    ===================================================== */

    @Override
    public Page<SaleDTO> getSalesByDateRange(
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable) {

        LocalDateTime start =
                startDate.atStartOfDay(CAMBODIA_ZONE).toLocalDateTime();

        LocalDateTime end =
                endDate.plusDays(1)
                       .atStartOfDay(CAMBODIA_ZONE)
                       .toLocalDateTime();

        return saleRepository.findByDateRange(start, end, pageable)
                .map(this::mapToDTO);
    }

    @Override
    public SaleDateRangeSummaryDTO getSalesSummaryForDateRange(LocalDate startDate, LocalDate endDate) {
        LocalDateTime start =
                startDate.atStartOfDay(CAMBODIA_ZONE).toLocalDateTime();
        LocalDateTime end =
                endDate.plusDays(1)
                        .atStartOfDay(CAMBODIA_ZONE)
                        .toLocalDateTime();
        BigDecimal totalSales = saleRepository.sumTotalSalesInDateRange(start, end);
        BigDecimal totalPurchaseCost = saleRepository.sumPurchaseCostInDateRange(start, end);
        long totalSalesCount = saleRepository.countSalesInDateRange(start, end);
        long normalSalesCount = saleRepository.countNormalSalesInDateRange(start, end);
        long convertedSalesCount = saleRepository.countConvertedSalesInDateRange(start, end);
        return new SaleDateRangeSummaryDTO(
                totalSales,
                totalPurchaseCost,
                totalSalesCount,
                normalSalesCount,
                convertedSalesCount);
    }

    @Override
    public Page<Sale> getSaleCurrentMonth(Pageable pageable) {

        LocalDate today = LocalDate.now(CAMBODIA_ZONE);
        LocalDate start = today.withDayOfMonth(1);
        LocalDate end = start.plusMonths(1);

        LocalDateTime startDateTime =
                start.atStartOfDay(CAMBODIA_ZONE).toLocalDateTime();
        LocalDateTime endDateTime =
                end.atStartOfDay(CAMBODIA_ZONE).toLocalDateTime();

        return saleRepository.findByDateRange(startDateTime, endDateTime, pageable);
    }

    @Override
    public List<SaleListDTO> findCurrentMonthSales() {

        LocalDate today = LocalDate.now(CAMBODIA_ZONE);
        LocalDate start = today.withDayOfMonth(1);
        LocalDate end = start.plusMonths(1);

        return saleRepository.findCurrentMonthSales(
                start.atStartOfDay(CAMBODIA_ZONE).toLocalDateTime(),
                end.atStartOfDay(CAMBODIA_ZONE).toLocalDateTime()
        );
    }

    /* =====================================================
       CREATE
    ===================================================== */

    @Override
    public Sale create(Sale sale) {

        if (sale.getItems() == null) {
            sale.setItems(new ArrayList<>());
        }

        Map<Long, Product> productsById = loadProducts(sale.getItems());
        BigDecimal total = BigDecimal.ZERO;

        for (SaleItem item : sale.getItems()) {

            Product product = productsById.get(item.getProduct().getId());
            BigDecimal quantity = item.getQty();
            if (quantity == null || quantity.signum() <= 0) {
                throw new IllegalArgumentException("Each sale item must have a positive quantity");
            }
            validateQuantityScale(quantity);
            if (item.getPrice() == null) {
                throw new IllegalArgumentException("Each sale item must have a price");
            }

            validateStock(product, quantity);
            decreaseStock(product, quantity);

            BigDecimal lineTotal = item.getPrice().multiply(quantity);
            item.setLineTotal(lineTotal);
            item.setProduct(product);
            item.setSale(sale);

            total = total.add(lineTotal);
        }

        sale.setTotalPrice(total);

        BigDecimal paid = safeAmount(sale.getPaidAmount());
        BigDecimal debt = total.subtract(paid);

        sale.setPaidAmount(paid);
        sale.setDebt(debt);

        Sale saved = saleRepository.save(sale);

        customerService.increaseDebt(saved.getCustomer().getId(), debt);

        createPaymentIfNeeded(saved, paid);

        return saved;
    }

    /* =====================================================
       UPDATE
    ===================================================== */

    @Override
    public Sale update(Long id, Sale newSale) {

        Sale existing = findById(id);

        // Restore old stock first
        restoreStock(existing);

        // Delete old payments
        paymentRepository.findBySale_Id(existing.getId())
                .forEach(paymentRepository::delete);

        // Recalculate like create
        existing.setItems(newSale.getItems());
        existing.setPaidAmount(newSale.getPaidAmount());
        existing.setRemark(newSale.getRemark());

        return create(existing); // reuse create logic safely
    }

    /* =====================================================
       DELETE
    ===================================================== */

    @Override
    public void delete(Long id) {

        Sale sale = findById(id);

        // Restore stock
        restoreStock(sale);

        // Reverse debt
        BigDecimal paid = safeAmount(sale.getPaidAmount());
        BigDecimal debt = sale.getTotalPrice().subtract(paid);

        customerService.decreaseDebt(
                sale.getCustomer().getId(),
                debt
        );

        // Delete payments
        paymentRepository.findBySale_Id(sale.getId())
                .forEach(paymentRepository::delete);

        saleRepository.delete(sale);
    }

    /* =====================================================
       CUSTOMER SALES
    ===================================================== */

    @Override
    public List<SaleDTO> findSaleByCustomerId(Long customerId) {

        return saleRepository.findByCustomerIdWithDetails(customerId)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public Page<CustomerSaleHistoryDTO> findSaleHistoryByCustomerId(Long customerId, Pageable pageable) {
        Page<SaleListDTO> salesPage = saleRepository.findCustomerHistoryByCustomerId(customerId, pageable)
                .map(sale -> new SaleListDTO(
                        sale.getId(),
                        sale.getCustomerId(),
                        sale.getCustomerName(),
                        sale.getTotalPrice(),
                        sale.getPaidAmount(),
                        sale.getCreatedAt(),
                        Boolean.TRUE.equals(sale.getConvertedFromDraft())));
        return addSaleItemNames(salesPage);
    }

    @Override
    public Page<ProductSaleHistoryDTO> findProductSaleHistoryByProductId(
            Long productId,
            Pageable pageable) {
        Page<SaleRepository.ProductSaleHistoryProjection> history =
                saleRepository.findProductSaleHistory(productId, pageable);
        Map<Long, BigDecimal> priceInBySaleItemId = calculateFifoPriceIn(productId);

        return history.map(item -> new ProductSaleHistoryDTO(
                item.getId(),
                item.getSaleId(),
                item.getProductName(),
                item.getSaleDate(),
                item.getCustomerName(),
                item.getQuantity(),
                item.getPrice(),
                priceInBySaleItemId.get(item.getId())));
    }

    private Map<Long, BigDecimal> calculateFifoPriceIn(Long productId) {
        List<SaleRepository.ProductSaleHistoryProjection> sales =
                saleRepository.findProductSalesForCosting(productId);
        List<PurchaseItemRepository.ProductPurchaseCostProjection> purchases =
                purchaseItemRepository.findProductPurchaseCosts(productId);
        BigDecimal totalPurchased = purchases.stream()
                .map(item -> safeAmount(item.getQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSold = sales.stream()
                .map(item -> safeAmount(item.getQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal currentStock = productRepository.findListProjectionById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found"))
                .getStock();
        BigDecimal openingStock = safeAmount(currentStock)
                .subtract(totalPurchased)
                .add(totalSold)
                .max(BigDecimal.ZERO);

        Deque<CostLot> fifoLots = new ArrayDeque<>();
        if (openingStock.signum() > 0) {
            fifoLots.addLast(new CostLot(openingStock, null));
        }

        List<InventoryCostEvent> events = new ArrayList<>();
        for (var item : purchases) {
            BigDecimal quantity = safeAmount(item.getQuantity());
            if (quantity.signum() > 0) {
                events.add(new InventoryCostEvent(
                        item.getPurchasedAt().toInstant(),
                        true,
                        item.getId(),
                        null,
                        quantity,
                        item.getPrice()));
            }
        }
        for (var item : sales) {
            BigDecimal quantity = safeAmount(item.getQuantity());
            if (quantity.signum() > 0) {
                events.add(new InventoryCostEvent(
                        item.getSaleDate().atZone(CAMBODIA_ZONE).toInstant(),
                        false,
                        item.getId(),
                        item.getId(),
                        quantity,
                        null));
            }
        }
        events.sort(Comparator
                .comparing(InventoryCostEvent::occurredAt)
                .thenComparingInt(event -> event.purchase() ? 0 : 1)
                .thenComparing(InventoryCostEvent::itemId));

        Map<Long, BigDecimal> priceInBySaleItemId = new LinkedHashMap<>();
        for (InventoryCostEvent event : events) {
            if (event.purchase()) {
                fifoLots.addLast(new CostLot(event.quantity(), event.unitCost()));
                continue;
            }

            BigDecimal remaining = event.quantity();
            BigDecimal totalCost = BigDecimal.ZERO;
            boolean hasUnknownCost = false;
            while (remaining.signum() > 0 && !fifoLots.isEmpty()) {
                CostLot lot = fifoLots.peekFirst();
                BigDecimal consumed = remaining.min(lot.remainingQuantity());
                if (lot.unitCost() == null) {
                    hasUnknownCost = true;
                } else {
                    totalCost = totalCost.add(consumed.multiply(lot.unitCost()));
                }
                remaining = remaining.subtract(consumed);
                lot.consume(consumed);
                if (lot.remainingQuantity().signum() == 0) {
                    fifoLots.removeFirst();
                }
            }

            BigDecimal priceIn = hasUnknownCost || remaining.signum() > 0
                    ? null
                    : totalCost.divide(event.quantity(), 6, RoundingMode.HALF_UP);
            priceInBySaleItemId.put(event.saleItemId(), priceIn);
        }
        return priceInBySaleItemId;
    }

    @Override
    public Page<CustomerSaleHistoryDTO> findSaleListByDateRange(
            LocalDate startDate,
            LocalDate endDate,
            Boolean convertedFromDraft,
            Pageable pageable) {
        LocalDateTime start =
                startDate.atStartOfDay(CAMBODIA_ZONE).toLocalDateTime();
        LocalDateTime end =
                endDate.plusDays(1).atStartOfDay(CAMBODIA_ZONE).toLocalDateTime();
        return addSaleItemNames(saleRepository.findSaleListByDateRange(
                start, end, convertedFromDraft, pageable));
    }

    private Page<CustomerSaleHistoryDTO> addSaleItemNames(Page<SaleListDTO> salesPage) {
        List<Long> saleIds = salesPage.getContent().stream()
                .map(SaleListDTO::id)
                .toList();

        Map<Long, List<String>> itemNamesBySaleId = new LinkedHashMap<>();
        if (!saleIds.isEmpty()) {
            for (SaleRepository.SaleItemNameProjection item
                    : saleRepository.findItemNamesBySaleIds(saleIds)) {
                itemNamesBySaleId.computeIfAbsent(item.getSaleId(), ignored -> new ArrayList<>())
                        .add(item.getProductName());
            }
        }

        return salesPage.map(sale -> new CustomerSaleHistoryDTO(
                sale.id(),
                sale.customerId(),
                sale.customerName(),
                sale.totalPrice(),
                sale.paidAmount(),
                sale.createdAt(),
                sale.convertedFromDraft(),
                itemNamesBySaleId.getOrDefault(sale.id(), List.of())
        ));
    }

    /* =====================================================
       PRIVATE HELPERS
    ===================================================== */

    private Map<Long, Product> loadProducts(List<SaleItem> items) {
        List<Long> productIds = items.stream()
                .map(item -> {
                    if (item.getProduct() == null || item.getProduct().getId() == null) {
                        throw new IllegalArgumentException("Each sale item must reference a product id");
                    }
                    return item.getProduct().getId();
                })
                .distinct()
                .toList();

        Map<Long, Product> productsById = new LinkedHashMap<>();
        productRepository.findAllById(productIds)
                .forEach(product -> productsById.put(product.getId(), product));

        if (productsById.size() != productIds.size()) {
            throw new RuntimeException("Product not found");
        }
        return productsById;
    }

    private void validateStock(Product product, BigDecimal quantity) {
        if (safeStock(product).compareTo(quantity) < 0) {
            throw new IllegalStateException(
                    "មិនមានស្តុកគ្រប់គ្រាន់ : " + product.getName()+"សូមបម្លែងការទិញជាមុនសិន!"
            );
        }
    }

    private void decreaseStock(Product product, BigDecimal quantity) {
        product.setStock(safeStock(product).subtract(quantity));
    }

    private void increaseStock(Product product, BigDecimal quantity) {
        product.setStock(safeStock(product).add(quantity));
    }

    private void restoreStock(Sale sale) {
        if (sale.getItems() == null) return;

        for (SaleItem item : sale.getItems()) {
            increaseStock(item.getProduct(), safeAmount(item.getQty()));
        }
    }

    private BigDecimal safeStock(Product product) {
        return product.getStock() == null ? BigDecimal.ZERO : product.getStock();
    }

    private void validateQuantityScale(BigDecimal quantity) {
        if (quantity.stripTrailingZeros().scale() > 6) {
            throw new IllegalArgumentException("Quantity supports up to 6 decimal places");
        }
    }

    private BigDecimal safeAmount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private record InventoryCostEvent(
            Instant occurredAt,
            boolean purchase,
            Long itemId,
            Long saleItemId,
            BigDecimal quantity,
            BigDecimal unitCost) {
    }

    private static final class CostLot {
        private BigDecimal remainingQuantity;
        private final BigDecimal unitCost;

        private CostLot(BigDecimal remainingQuantity, BigDecimal unitCost) {
            this.remainingQuantity = remainingQuantity;
            this.unitCost = unitCost;
        }

        private BigDecimal remainingQuantity() {
            return remainingQuantity;
        }

        private BigDecimal unitCost() {
            return unitCost;
        }

        private void consume(BigDecimal quantity) {
            remainingQuantity = remainingQuantity.subtract(quantity);
        }
    }

    private void createPaymentIfNeeded(Sale sale, BigDecimal paid) {

        if (paid.compareTo(BigDecimal.ZERO) <= 0) return;

        Payment payment = new Payment();
        payment.setCustomer(sale.getCustomer());
        payment.setSale(sale);
        payment.setAmount(paid);
        payment.setRemark("បង់ជាមួយការទិញ#" + sale.getId());

        paymentRepository.save(payment);
    }

    private SaleDTO mapToDTO(Sale sale) {

        SaleDTO dto = new SaleDTO();
        dto.setId(sale.getId());

        dto.setCustomer(
                new SaleDTO.CustomerDTO(
                        sale.getCustomer().getId(),
                        sale.getCustomer().getName()
                )
        );

        dto.setTotalPrice(sale.getTotalPrice());
        dto.setPaidAmount(sale.getPaidAmount());
        dto.setDebt(sale.getDebt());
        dto.setCreatedAt(sale.getCreatedAt());
        dto.setRemark(sale.getRemark());
        dto.setConvertedFromDraft(sale.isConvertedFromDraft());

        List<SaleItemDTO> items = sale.getItems()
                .stream()
                .map(i -> {
                    String productName = i.getProduct().getName();
                    return new SaleItemDTO(
                            productName,
                            new SaleDTO.ProductDTO(productName),
                            i.getQty(),
                            i.getPrice(),
                            i.getLineTotal());
                })
                .collect(Collectors.toList());

        dto.setItems(items);

        return dto;
    }
}