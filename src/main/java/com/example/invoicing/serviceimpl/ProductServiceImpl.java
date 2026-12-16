package com.example.invoicing.serviceimpl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.example.invoicing.dto.ProductListDTO;
import com.example.invoicing.dto.ProductInventorySummaryDTO;
import com.example.invoicing.dto.ProductHistorySummaryDTO;
import com.example.invoicing.entity.Product;
import com.example.invoicing.repository.ProductRepository;
import com.example.invoicing.repository.PurchaseItemRepository;
import com.example.invoicing.repository.SaleRepository;
import com.example.invoicing.service.ProductService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

	private final ProductRepository repo;
	private final PurchaseItemRepository purchaseItemRepository;
	private final SaleRepository saleRepository;

	@Override
	public List<ProductListDTO> findAll() {
		return repo.findAllListProjection();
	}

	@Override
	public Page<ProductListDTO> findPage(String search, Pageable pageable) {
		return repo.pageAllListProjection(search, pageable);
	}

	@Override
	public ProductInventorySummaryDTO getInventorySummary() {
		Map<Long, List<PurchaseItemRepository.ProductPurchaseCostProjection>> purchaseLotsByProduct =
				new HashMap<>();
		for (PurchaseItemRepository.ProductPurchaseCostProjection lot
				: purchaseItemRepository.findAllProductPurchaseCosts()) {
			purchaseLotsByProduct
					.computeIfAbsent(lot.getProductId(), ignored -> new ArrayList<>())
					.add(lot);
		}

		BigDecimal totalPurchaseValue = BigDecimal.ZERO;
		int productsWithUnpricedStock = 0;
		for (ProductRepository.ProductStockProjection product : repo.findStocksForValuation()) {
			BigDecimal remainingStock = product.getStock() == null
					? BigDecimal.ZERO
					: product.getStock().max(BigDecimal.ZERO);
			List<PurchaseItemRepository.ProductPurchaseCostProjection> purchaseLots =
					purchaseLotsByProduct.getOrDefault(product.getId(), List.of());
			boolean hasUnpricedStock = false;

			// FIFO sales consume the oldest lots first, leaving newer lots in stock.
			for (int index = purchaseLots.size() - 1;
					index >= 0 && remainingStock.signum() > 0;
					index--) {
				PurchaseItemRepository.ProductPurchaseCostProjection lot = purchaseLots.get(index);
				BigDecimal lotQuantity = lot.getQuantity() == null
						? BigDecimal.ZERO
						: lot.getQuantity().max(BigDecimal.ZERO);
				BigDecimal valuedQuantity = remainingStock.min(lotQuantity);

				if (lot.getPrice() == null && valuedQuantity.signum() > 0) {
					hasUnpricedStock = true;
				} else if (lot.getPrice() != null) {
					totalPurchaseValue = totalPurchaseValue.add(valuedQuantity.multiply(lot.getPrice()));
				}

				remainingStock = remainingStock.subtract(valuedQuantity);
			}

			if (remainingStock.signum() > 0) {
				hasUnpricedStock = true;
			}
			if (hasUnpricedStock) {
				productsWithUnpricedStock++;
			}
		}

		return new ProductInventorySummaryDTO(
				totalPurchaseValue.doubleValue(),
				repo.sumCurrentStockSalesEstimate(),
				productsWithUnpricedStock);
	}

	@Override
	public ProductHistorySummaryDTO getProductHistorySummary(Long productId) {
		SaleRepository.ProductSaleSummaryProjection sales =
				saleRepository.summarizeProductSales(productId);
		PurchaseItemRepository.ProductPurchaseSummaryProjection purchases =
				purchaseItemRepository.summarizeProductPurchases(productId);

		BigDecimal averageSalePrice = sales.getAverageUnitPrice();
		BigDecimal averagePurchasePrice = purchases.getAverageUnitPrice();
		BigDecimal averageProfit = averageSalePrice == null || averagePurchasePrice == null
				? null
				: averageSalePrice.subtract(averagePurchasePrice);

		return new ProductHistorySummaryDTO(
				sales.getTotalQuantity(),
				sales.getTotalRevenue(),
				averagePurchasePrice,
				averageSalePrice,
				averageProfit);
	}

	@Override
	public ProductListDTO findById(Long id) {
		return repo.findListProjectionById(id)
				.orElseThrow(() -> new RuntimeException("Product not found"));
	}

	@Override
	public Product create(Product product) {
		validateStockScale(product.getStock());
		return repo.save(product);
	}

	@Override
	public Product update(Long id, Product data) {
		validateStockScale(data.getStock());
		Product p = repo.findById(id).orElseThrow(() -> new RuntimeException("Product not found"));
	    p.setName(data.getName());
	    p.setPrice(data.getPrice());
	    p.setProductColor(data.getProductColor());
	    p.setProductType(data.getProductType());
	    p.setAlternativeNames(data.getAlternativeNames());
	    p.setStock(data.getStock());
	    p.setRemark(data.getRemark());
	    p.setPurchasePrice(data.getPurchasePrice());
		return repo.save(p);
	}

	@Override
	public void delete(Long id) {
		repo.deleteById(id);
	}

	private void validateStockScale(BigDecimal stock) {
		if (stock != null && stock.stripTrailingZeros().scale() > 6) {
			throw new IllegalArgumentException("Stock supports up to 6 decimal places");
		}
	}
}
