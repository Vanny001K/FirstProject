package com.example.invoicing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.invoicing.entity.Customer;
import com.example.invoicing.entity.Payment;
import com.example.invoicing.entity.Product;
import com.example.invoicing.entity.Purchase;
import com.example.invoicing.entity.PurchaseItem;
import com.example.invoicing.entity.Sale;
import com.example.invoicing.entity.SaleItem;
import com.example.invoicing.repository.CustomerRepository;
import com.example.invoicing.repository.PaymentRepository;
import com.example.invoicing.repository.ProductRepository;
import com.example.invoicing.repository.PurchaseRepository;
import com.example.invoicing.repository.SaleRepository;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:invoicing-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.flyway.enabled=false",
		"server.servlet.session.cookie.same-site=None",
		"app.auth.username=test-user",
		"app.auth.password=test-password",
		"app.cors.allowed-origins=http://localhost:5173,https://reactwebtest-s1rl.onrender.com",
		"telegram.bot.token=test-token"
})
@AutoConfigureMockMvc
class ProductApiSampleApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private CustomerRepository customerRepository;

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private PurchaseRepository purchaseRepository;

	@Autowired
	private PaymentRepository paymentRepository;

	@Autowired
	private SaleRepository saleRepository;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void contextLoads() {
	}

	@Test
	void corsAllowsNewRenderFrontendOrigin() throws Exception {
		mockMvc.perform(options("/api/auth/csrf")
				.header("Origin", "https://reactwebtest-s1rl.onrender.com")
				.header("Access-Control-Request-Method", "GET"))
				.andExpect(status().isOk())
				.andExpect(header().string(
						"Access-Control-Allow-Origin",
						"https://reactwebtest-s1rl.onrender.com"))
				.andExpect(header().string("Access-Control-Allow-Credentials", "true"));
	}

	@Test
	void spaRoutesForwardToIndexWithoutAuthentication() throws Exception {
		mockMvc.perform(get("/customers"))
				.andExpect(status().isOk())
				.andExpect(forwardedUrl("/index.html"));
	}

	@Test
	void salesDateRangeReturnsSerializableSaleItems() throws Exception {
		Customer customer = new Customer();
		customer.setName("Sales list test customer");
		customer = customerRepository.save(customer);

		Product product = Product.builder()
				.name("Sales list test product")
				.price(10.0)
				.purchasePrice(5.0)
				.stock(new BigDecimal("2.5"))
				.build();
		product = productRepository.save(product);

		LocalDate today = LocalDate.now(ZoneId.of("Asia/Phnom_Penh"));
		Sale sale = new Sale();
		sale.setCustomer(customer);
		sale.setCreatedAt(today.atTime(12, 0));
		sale.setPaidAmount(BigDecimal.ZERO);
		sale.setDebt(BigDecimal.ZERO);

		SaleItem item = new SaleItem();
		item.setProduct(product);
		item.setQty(new BigDecimal("0.25"));
		item.setPrice(BigDecimal.TEN);
		item.setLineTotal(new BigDecimal("2.50"));
		item.setSale(sale);
		sale.setItems(new ArrayList<>(List.of(item)));
		sale.setTotalPrice(new BigDecimal("2.50"));
		saleRepository.save(sale);
		assertEquals(
				0,
				productRepository.findListProjectionById(product.getId())
						.orElseThrow()
						.getStock()
						.compareTo(new BigDecimal("2.5")));
		assertNotNull(productRepository.sumCurrentStockSalesEstimate());

		MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
				.andExpect(status().isOk())
				.andReturn();
		Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
		String csrfToken = objectMapper.readTree(csrfResult.getResponse().getContentAsString())
				.get("token")
				.asText();

		MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
				.cookie(csrfCookie)
				.header("X-XSRF-TOKEN", csrfToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"test-user\",\"password\":\"test-password\"}"))
				.andExpect(status().isNoContent())
				.andReturn();
		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

		mockMvc.perform(get("/api/sales/by-date")
				.param("startDate", today.toString())
				.param("endDate", today.toString())
				.param("page", "0")
				.param("size", "15")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].customer.name")
						.value("Sales list test customer"))
				.andExpect(jsonPath("$.content[0].items[0].productName")
						.value("Sales list test product"))
				.andExpect(jsonPath("$.content[0].items[0].qty").value(0.25));

		mockMvc.perform(get("/api/sales/by-date/list")
				.param("startDate", today.toString())
				.param("endDate", today.toString())
				.param("page", "0")
				.param("size", "15")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].customerName")
						.value("Sales list test customer"))
				.andExpect(jsonPath("$.content[0].itemNames[0]")
						.value("Sales list test product"));

		mockMvc.perform(get("/api/sales/" + sale.getId())
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].product.name")
						.value("Sales list test product"))
				.andExpect(jsonPath("$.items[0].qty").value(0.25))
				.andExpect(jsonPath("$.debt").value(0));
	}

	@Test
	void saleTimestampPersistsAsPhnomPenhLocalTime() {
		Customer customer = new Customer();
		customer.setName("Sale timestamp test customer");
		customer = customerRepository.save(customer);

		LocalDateTime expected = LocalDateTime.of(2001, 12, 12, 18, 46, 3, 468_000_000);
		Sale sale = new Sale();
		sale.setCustomer(customer);
		sale.setCreatedAt(expected);
		sale.setPaidAmount(BigDecimal.ZERO);
		sale.setDebt(BigDecimal.ZERO);
		sale.setItems(new ArrayList<>());
		saleRepository.saveAndFlush(sale);
		entityManager.clear();

		assertEquals(expected, saleRepository.findById(sale.getId()).orElseThrow().getCreatedAt());
		String storedTimestamp = jdbcTemplate.queryForObject(
				"SELECT CAST(created_at AS VARCHAR) FROM sales WHERE id = ?",
				String.class,
				sale.getId());
		assertNotNull(storedTimestamp);
		assertTrue(storedTimestamp.startsWith("2001-12-12 18:46:03"));
	}

	@Test
	void customerHistoryEndpointsReturnOnlyRequestedPage() throws Exception {
		Customer customer = new Customer();
		customer.setName("Customer history page test");
		customer = customerRepository.save(customer);

		Product product = Product.builder()
				.name("Customer history item")
				.price(1.0)
				.purchasePrice(0.5)
				.stock(BigDecimal.ONE)
				.build();
		product = productRepository.save(product);

		for (int index = 0; index < 2; index++) {
			Payment payment = new Payment();
			payment.setCustomer(customer);
			payment.setAmount(BigDecimal.valueOf(index + 1));
			payment.setPaymentDate(LocalDateTime.now().plusMinutes(index));
			paymentRepository.save(payment);

			Sale sale = new Sale();
			sale.setCustomer(customer);
			sale.setCreatedAt(LocalDateTime.now().plusMinutes(index));
			SaleItem item = new SaleItem();
			item.setProduct(product);
			item.setQty(BigDecimal.ONE);
			item.setPrice(BigDecimal.ONE);
			item.setLineTotal(BigDecimal.ONE);
			item.setSale(sale);
			sale.setItems(List.of(item));
			saleRepository.save(sale);
		}
		MockHttpSession session = authenticatedSession();

		mockMvc.perform(get("/api/customers/" + customer.getId() + "/payments/history")
				.param("page", "0")
				.param("size", "1")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.number").value(0));

		mockMvc.perform(get("/api/customers/" + customer.getId() + "/sales/history")
				.param("page", "0")
				.param("size", "1")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].customerName")
						.value("Customer history page test"))
				.andExpect(jsonPath("$.content[0].convertedFromDraft").value(false))
				.andExpect(jsonPath("$.content[0].itemNames[0]")
						.value("Customer history item"));

		mockMvc.perform(get("/api/customers/" + customer.getId() + "/sales")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].items[0].productName")
						.value("Customer history item"));

		mockMvc.perform(get("/api/customers/" + customer.getId() + "/payments")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].amount").isNotEmpty());

		mockMvc.perform(get("/api/customers/" + customer.getId() + "/debt-reminder")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.customerName").value("Customer history page test"))
				.andExpect(jsonPath("$.lastPaymentAmount").isNotEmpty())
				.andExpect(jsonPath("$.latestUnpaidSale.items[0].productName")
						.value("Customer history item"));

		LocalDate currentDate = LocalDate.now(ZoneId.of("Asia/Phnom_Penh"));
		mockMvc.perform(get("/api/payments/reports/paged")
				.param("year", String.valueOf(currentDate.getYear()))
				.param("month", String.valueOf(currentDate.getMonthValue()))
				.param("search", "Customer history page test")
				.param("page", "0")
				.param("size", "1")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.totalAmount").value(3));
	}

	@Test
	void purchaseApiCreatesPurchaseFromMultipleProductIds() throws Exception {
		Product firstProduct = productRepository.save(Product.builder()
				.name("Purchase request item A")
				.purchasePrice(1.25)
				.stock(BigDecimal.ZERO)
				.build());
		Product secondProduct = productRepository.save(Product.builder()
				.name("Purchase request item B")
				.purchasePrice(2.5)
				.stock(BigDecimal.ZERO)
				.build());
		AuthenticatedRequest auth = authenticatedRequest();
		String payload = """
				{
				  "supplier": "Purchase API test",
				  "remark": "Multi-item payload",
				  "fromSaleDrafts": true,
				  "items": [
				    {"productId": %d, "quantity": 2, "price": 1.25},
				    {"product": {"id": %d}, "quantity": 0.5, "price": 2.50}
				  ]
				}
				""".formatted(firstProduct.getId(), secondProduct.getId());

		mockMvc.perform(post("/api/purchases")
				.session(auth.session())
				.cookie(auth.csrfCookie())
				.header("X-XSRF-TOKEN", auth.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalPrice").value(3.75))
				.andExpect(jsonPath("$.fromSaleDrafts").value(true))
				.andExpect(jsonPath("$.items.length()").value(2));

		assertEquals(0, productRepository.findById(firstProduct.getId()).orElseThrow()
				.getStock().compareTo(new BigDecimal("2")));
		assertEquals(0, productRepository.findById(secondProduct.getId()).orElseThrow()
				.getStock().compareTo(new BigDecimal("0.5")));
	}

	@Test
	void spendingReportIncludesPurchaseAndManualBusinessAndPersonalRecords() throws Exception {
		LocalDate spendDate = LocalDate.of(2024, 6, 18);
		ZoneId businessZone = ZoneId.of("Asia/Phnom_Penh");
		Purchase purchase = Purchase.builder()
				.supplier("Spending report test")
				.createdAt(spendDate.atTime(10, 0).atZone(businessZone))
				.totalPrice(new BigDecimal("10.00"))
				.build();
		purchaseRepository.save(purchase);
		AuthenticatedRequest auth = authenticatedRequest();

		mockMvc.perform(post("/api/spending")
				.session(auth.session())
				.cookie(auth.csrfCookie())
				.header("X-XSRF-TOKEN", auth.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"category":"BUSINESS","description":"Delivery","amount":2.50,"date":"2024-06-18"}
						"""))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/spending")
				.session(auth.session())
				.cookie(auth.csrfCookie())
				.header("X-XSRF-TOKEN", auth.csrfToken())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"category":"PERSONAL","description":"Lunch","amount":3.25,"date":"2024-06-18"}
						"""))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/spending")
				.param("startDate", "2024-06-18")
				.param("endDate", "2024-06-18")
				.session(auth.session()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.businessTotal").value(12.5))
				.andExpect(jsonPath("$.personalTotal").value(3.25))
				.andExpect(jsonPath("$.combinedTotal").value(15.75))
				.andExpect(jsonPath("$.records.length()").value(3));
	}

	@Test
	void productHistoryReturnsPaginatedSaleItemDetails() throws Exception {
		Customer customer = new Customer();
		customer.setName("Product history test customer");
		customer = customerRepository.save(customer);

		Product product = Product.builder()
				.name("Product history test item")
				.price(3.0)
				.purchasePrice(1.0)
				.stock(BigDecimal.TEN)
				.build();
		product = productRepository.save(product);

		Sale sale = new Sale();
		sale.setCustomer(customer);
		sale.setCreatedAt(LocalDateTime.of(2020, 1, 1, 12, 0));
		SaleItem item = new SaleItem();
		item.setProduct(product);
		item.setQty(new BigDecimal("1.5"));
		item.setPrice(new BigDecimal("2.75"));
		item.setSale(sale);
		sale.setItems(List.of(item));
		saleRepository.save(sale);

		MockHttpSession session = authenticatedSession();

		mockMvc.perform(get("/api/sales/products/" + product.getId() + "/history")
				.param("page", "0")
				.param("size", "1")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].productName")
						.value("Product history test item"))
				.andExpect(jsonPath("$.content[0].customerName")
						.value("Product history test customer"))
				.andExpect(jsonPath("$.content[0].quantity").value(1.5))
				.andExpect(jsonPath("$.content[0].price").value(2.75))
				.andExpect(jsonPath("$.content[0].saleDate").isNotEmpty());
	}

	@Test
	void productHistoryUsesFifoPurchaseCostPerSaleItem() throws Exception {
		Customer customer = new Customer();
		customer.setName("FIFO history test customer");
		customer = customerRepository.save(customer);

		Product product = Product.builder()
				.name("FIFO history test item")
				.price(10.0)
				.purchasePrice(8.0)
				.stock(new BigDecimal("2"))
				.build();
		product = productRepository.save(product);

		ZoneId zone = ZoneId.of("Asia/Phnom_Penh");
		savePurchase(product, ZonedDateTime.of(
				LocalDateTime.of(2025, 1, 1, 9, 0), zone),
				new BigDecimal("2"), new BigDecimal("5"));
		saveSale(customer, product, LocalDateTime.of(2025, 1, 2, 9, 0),
				BigDecimal.ONE, BigDecimal.TEN);
		savePurchase(product, ZonedDateTime.of(
				LocalDateTime.of(2025, 1, 3, 9, 0), zone),
				new BigDecimal("3"), new BigDecimal("8"));
		saveSale(customer, product, LocalDateTime.of(2025, 1, 4, 9, 0),
				new BigDecimal("2"), BigDecimal.TEN);

		mockMvc.perform(get("/api/sales/products/" + product.getId() + "/history")
				.param("page", "0")
				.param("size", "10")
				.session(authenticatedSession()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].priceIn").value(6.5))
				.andExpect(jsonPath("$.content[1].priceIn").value(5));
	}

	@Test
	void productHistoryIncludesPurchaseEventsAndSummaryMetrics() throws Exception {
		Customer customer = new Customer();
		customer.setName("Purchase history summary customer");
		customer = customerRepository.save(customer);

		Product product = Product.builder()
				.name("Purchase history summary item")
				.price(3.5)
				.purchasePrice(2.4)
				.stock(new BigDecimal("50"))
				.build();
		product = productRepository.save(product);

		ZoneId zone = ZoneId.of("Asia/Phnom_Penh");
		savePurchase(product, ZonedDateTime.of(
				LocalDateTime.of(2025, 11, 5, 10, 15), zone),
				new BigDecimal("50"), new BigDecimal("2.40"));
		saveSale(customer, product, LocalDateTime.of(2025, 12, 13, 8, 23),
				new BigDecimal("2"), new BigDecimal("3.50"));

		MockHttpSession session = authenticatedSession();
		mockMvc.perform(get("/api/purchases/products/" + product.getId() + "/history")
				.param("page", "0")
				.param("size", "10")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].purchaseId").isNotEmpty())
				.andExpect(jsonPath("$.content[0].supplier").value("History test supplier"))
				.andExpect(jsonPath("$.content[0].quantity").value(50))
				.andExpect(jsonPath("$.content[0].purchasePrice").value(2.4))
				.andExpect(jsonPath("$.content[0].marketPrice").value(3.5));

		mockMvc.perform(get("/api/products/" + product.getId() + "/history/summary")
				.session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalSoldQuantity").value(2))
				.andExpect(jsonPath("$.totalSalesAmount").value(7))
				.andExpect(jsonPath("$.averagePurchasePrice").value(2.4))
				.andExpect(jsonPath("$.averageSalePrice").value(3.5))
				.andExpect(jsonPath("$.averageProfitPerUnit").value(1.1));
	}

	@Test
	void productSummaryValuesRemainingStockByFifoAndCurrentSalePrice() throws Exception {
		MockHttpSession session = authenticatedSession();
		MvcResult beforeResult = mockMvc.perform(get("/api/products/summary")
				.session(session))
				.andExpect(status().isOk())
				.andReturn();
		var before = objectMapper.readTree(beforeResult.getResponse().getContentAsString());
		double purchaseValueBefore = before.get("totalPurchaseValue").asDouble();
		double saleEstimateBefore = productRepository.sumCurrentStockSalesEstimate();

		Customer customer = new Customer();
		customer.setName("Inventory valuation test customer");
		customer = customerRepository.save(customer);
		Product product = Product.builder()
				.name("Inventory summary test item")
				.price(2.0)
				.purchasePrice(1.5)
				.stock(new BigDecimal("10"))
				.build();
		product = productRepository.save(product);
		ZoneId zone = ZoneId.of("Asia/Phnom_Penh");
		savePurchase(product, ZonedDateTime.of(
				LocalDateTime.of(2025, 1, 1, 9, 0), zone),
				new BigDecimal("10"), BigDecimal.ONE);
		savePurchase(product, ZonedDateTime.of(
				LocalDateTime.of(2025, 1, 2, 9, 0), zone),
				new BigDecimal("2"), new BigDecimal("1.5"));
		saveSale(customer, product, LocalDateTime.of(2025, 1, 3, 9, 0),
				new BigDecimal("2"), new BigDecimal("2"));

		MvcResult result = mockMvc.perform(get("/api/products/summary")
				.session(session))
				.andExpect(status().isOk())
				.andReturn();
		var summary = objectMapper.readTree(result.getResponse().getContentAsString());
		assertEquals(purchaseValueBefore + 11, summary.get("totalPurchaseValue").asDouble(), 0.0001);
		assertEquals(saleEstimateBefore + 20, summary.get("totalSalesValue").asDouble(), 0.0001);
		assertEquals(before.get("productsWithUnpricedStock").asInt(),
				summary.get("productsWithUnpricedStock").asInt());
	}

	private void savePurchase(
			Product product,
			ZonedDateTime createdAt,
			BigDecimal quantity,
			BigDecimal price) {
		Purchase purchase = Purchase.builder()
				.supplier("History test supplier")
				.createdAt(createdAt)
				.totalPrice(quantity.multiply(price))
				.items(new ArrayList<>())
				.build();
		PurchaseItem item = new PurchaseItem();
		item.setProduct(product);
		item.setQuantity(quantity);
		item.setPrice(price);
		item.setLineTotal(quantity.multiply(price));
		item.setPurchase(purchase);
		purchase.getItems().add(item);
		purchaseRepository.save(purchase);
	}

	private void saveSale(
			Customer customer,
			Product product,
			LocalDateTime createdAt,
			BigDecimal quantity,
			BigDecimal price) {
		Sale sale = new Sale();
		sale.setCustomer(customer);
		sale.setCreatedAt(createdAt);
		sale.setPaidAmount(BigDecimal.ZERO);
		SaleItem item = new SaleItem();
		item.setProduct(product);
		item.setQty(quantity);
		item.setPrice(price);
		item.setLineTotal(quantity.multiply(price));
		item.setSale(sale);
		sale.setItems(new ArrayList<>(List.of(item)));
		sale.setTotalPrice(quantity.multiply(price));
		saleRepository.save(sale);
	}

	@Test
	void loginCreatesSessionAndLogoutInvalidatesIt() throws Exception {
		MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token").isNotEmpty())
				.andReturn();

		MockHttpServletResponse csrfResponse = csrfResult.getResponse();
		Cookie csrfCookie = csrfResponse.getCookie("XSRF-TOKEN");
		assertNotNull(csrfCookie);
		assertEquals("None", csrfCookie.getAttribute("SameSite"));
		String csrfToken = objectMapper.readTree(csrfResponse.getContentAsString())
				.get("token")
				.asText();

		MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
				.cookie(csrfCookie)
				.header("X-XSRF-TOKEN", csrfToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"test-user\",\"password\":\"test-password\"}"))
				.andExpect(status().isNoContent())
				.andReturn();

		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		assertNotNull(session);

		mockMvc.perform(get("/api/auth/session").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("test-user"));

		mockMvc.perform(get("/api/products"))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/auth/logout")
				.cookie(csrfCookie)
				.session(session)
				.header("X-XSRF-TOKEN", csrfToken))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/auth/session"))
				.andExpect(status().isUnauthorized());
	}

	private MockHttpSession authenticatedSession() throws Exception {
		return authenticatedRequest().session();
	}

	private AuthenticatedRequest authenticatedRequest() throws Exception {
		MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
				.andExpect(status().isOk())
				.andReturn();
		Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
		String csrfToken = objectMapper.readTree(csrfResult.getResponse().getContentAsString())
				.get("token")
				.asText();

		MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
				.cookie(csrfCookie)
				.header("X-XSRF-TOKEN", csrfToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"test-user\",\"password\":\"test-password\"}"))
				.andExpect(status().isNoContent())
				.andReturn();
		return new AuthenticatedRequest(
				(MockHttpSession) loginResult.getRequest().getSession(false),
				csrfCookie,
				csrfToken);
	}

	private record AuthenticatedRequest(MockHttpSession session, Cookie csrfCookie, String csrfToken) {}
}
