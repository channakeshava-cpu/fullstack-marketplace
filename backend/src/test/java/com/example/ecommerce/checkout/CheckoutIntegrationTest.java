
package com.example.ecommerce.checkout;

import com.example.ecommerce.config.PostgresTestContainerConfiguration;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.repository.*;
import com.example.ecommerce.service.JwtService;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestContainerConfiguration.class)
class CheckoutIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CheckoutIdempotencyRepository checkoutIdempotencyRepository;

    @Autowired
    private JwtService jwtService;

    private User createCustomer(String name, String email) {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User customer = new User(
                name,
                email,
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        customer.addRole(customerRole);

        return userRepository.saveAndFlush(customer);
    }

    private String generateToken(User user) {

        return jwtService.generateToken(
                user.getId(),
                user.getEmail(),
                Set.of("CUSTOMER")
        );
    }

    private Product createProduct(
            String name,
            BigDecimal price,
            Integer stockQuantity,
            boolean active
    ) {

        Category category = categoryRepository.saveAndFlush(
                new Category(
                        "Checkout Test Category " + name,
                        "Category for checkout integration testing"
                )
        );

        Product product = new Product(
                name,
                "Product created for checkout integration testing",
                price,
                stockQuantity,
                active
        );

        product.setCategory(category);

        return productRepository.saveAndFlush(product);
    }

    @Test
    void shouldSuccessfullyCheckoutCart() throws Exception {

        // 1. Create customer
        User customer = createCustomer(
                "Checkout Test Customer",
                "checkout.test.customer@example.com"
        );

        String token = generateToken(customer);

        // 2. Create product
        Product product = createProduct(
                "Checkout Test Keyboard",
                new BigDecimal("2499.00"),
                10,
                true
        );

        // 3. Add product to customer's cart
        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content("""
                                {
                                    "productId": %d,
                                    "quantity": 2
                                }
                                """.formatted(product.getId())))
                .andExpect(status().isCreated());

        Cart cart = cartRepository.findByUserId(customer.getId())
                .orElseThrow();

        // 4. Perform checkout
        mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", "checkout-success-001"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").isNumber())
                .andExpect(jsonPath("$.userId").value(customer.getId()))
                .andExpect(jsonPath("$.totalAmount").value(4998.00))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].productId").value(product.getId()))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].unitPrice").value(2499.00));

        // 5. Verify inventory deduction
        Product updatedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertEquals(8, updatedProduct.getStockQuantity());

        // 6. Verify cart clearing
        assertEquals(
                0L,
                cartItemRepository.countByCartId(cart.getId())
        );

        // 7. Verify exactly one order
        assertEquals(
                1,
                orderRepository.findByUserId(customer.getId()).size()
        );

        // 8. Verify idempotency record
        assertEquals(
                1,
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(
                                customer.getId(),
                                "checkout-success-001"
                        )
                        .stream()
                        .count()
        );
    }


    @Test
    void shouldReturnSameOrderWhenCheckoutIsRetriedWithSameIdempotencyKey() throws Exception {

        User customer = createCustomer(
                "Idempotency Test Customer",
                "idempotency.test.customer@example.com"
        );

        String token = generateToken(customer);

        Product product = createProduct(
                "Idempotency Test Product",
                new BigDecimal("1000.00"),
                10,
                true
        );

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content("""
                {"productId": %d, "quantity": 2}
                """.formatted(product.getId())))
                .andExpect(status().isCreated());

        String idempotencyKey = "checkout-retry-test-001";

        // First checkout request
        String firstResponse = mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", idempotencyKey))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Retry with exactly the same key
        String secondResponse = mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", idempotencyKey))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Both responses must represent the same order
        assertEquals(firstResponse, secondResponse);

        // Inventory must be deducted only once
        Product updatedProduct = productRepository
                .findById(product.getId())
                .orElseThrow();

        assertEquals(8, updatedProduct.getStockQuantity());

        // Only one order should exist
        assertEquals(
                1,
                orderRepository.findByUserId(customer.getId()).size()
        );

        // Only one idempotency record should exist
        assertTrue(
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(
                                customer.getId(),
                                idempotencyKey
                        )
                        .isPresent()
        );
    }


    @Test
    void shouldPreserveCartWhenCheckoutFailsDueToInsufficientStock() throws Exception {

        User customer = createCustomer(
                "Stock Failure Customer",
                "stock.failure.customer@example.com"
        );

        String token = generateToken(customer);

        Product product = createProduct(
                "Stock Failure Product",
                new BigDecimal("1500.00"),
                5,
                true
        );

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content("""
                {"productId": %d, "quantity": 2}
                """.formatted(product.getId())))
                .andExpect(status().isCreated());

        Product productToUpdate = productRepository
                .findById(product.getId())
                .orElseThrow();

        productToUpdate.setStockQuantity(1);
        productRepository.saveAndFlush(productToUpdate);

        Cart cart = cartRepository.findByUserId(customer.getId())
                .orElseThrow();

        int ordersBefore = orderRepository.findByUserId(customer.getId()).size();

        mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", "checkout-stock-failure-001"))
                .andExpect(status().isConflict());

        // Cart item must remain
        assertEquals(1L, cartItemRepository.countByCartId(cart.getId()));

        // No order should be created
        assertEquals(
                ordersBefore,
                orderRepository.findByUserId(customer.getId()).size()
        );



        // Inventory must remain unchanged
        Product updatedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertEquals(1, updatedProduct.getStockQuantity());

        // Failed idempotency record must be rolled back
        assertTrue(
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(
                                customer.getId(),
                                "checkout-stock-failure-001"
                        )
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectCheckoutWhenCartIsEmpty() throws Exception {

        // Arrange: Create customer
        User customer = createCustomer("name","emptycheckout@test.com");
        String token = generateToken(customer);

        // Create an empty cart
        mockMvc.perform(get("/api/cart")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        int ordersBefore =
                orderRepository.findByUserId(customer.getId()).size();

        // Act & Assert: Attempt checkout with an empty cart
        mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", "checkout-empty-cart-001"))
                .andExpect(status().isConflict());

        // Verify: No order was created
        assertEquals(
                ordersBefore,
                orderRepository.findByUserId(customer.getId()).size()
        );

        // Verify: No idempotency record was persisted
        assertTrue(
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(
                                customer.getId(),
                                "checkout-empty-cart-001"
                        )
                        .isEmpty()
        );
    }
    @Test
    void shouldPreserveCartWhenCheckoutFailsDueToInactiveProduct() throws Exception {

        User customer = createCustomer(
                "Inactive Checkout Customer",
                "inactive.checkout.customer@example.com"
        );

        String token = generateToken(customer);

        Product product = createProduct(
                "Inactive Checkout Product",
                new BigDecimal("1500.00"),
                10,
                true
        );

        // Add product while it is active
        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content("""
                            {"productId": %d, "quantity": 2}
                            """.formatted(product.getId())))
                .andExpect(status().isCreated());

        Cart cart = cartRepository.findByUserId(customer.getId())
                .orElseThrow();

        // Deactivate product after adding it to cart
        product.setActive(false);
        productRepository.saveAndFlush(product);

        int ordersBefore = orderRepository.findByUserId(customer.getId()).size();

        mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", "checkout-inactive-001"))
                .andExpect(status().isBadRequest());

        // Cart must remain unchanged
        assertEquals(1L, cartItemRepository.countByCartId(cart.getId()));

        // No order should be created
        assertEquals(
                ordersBefore,
                orderRepository.findByUserId(customer.getId()).size()
        );

        // No idempotency record should remain
        assertTrue(
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(
                                customer.getId(),
                                "checkout-inactive-001"
                        )
                        .isEmpty()
        );

        // Inventory must remain unchanged
        Product updatedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertEquals(10, updatedProduct.getStockQuantity());
    }

    @Test
    void shouldAllowDifferentCustomersToUseSameIdempotencyKey() throws Exception {

        User customerA = createCustomer(
                "Customer A",
                "idempotency.customer.a@example.com"
        );

        User customerB = createCustomer(
                "Customer B",
                "idempotency.customer.b@example.com"
        );

        String tokenA = generateToken(customerA);
        String tokenB = generateToken(customerB);

        Product product = createProduct(
                "Shared Idempotency Product",
                new BigDecimal("1000.00"),
                10,
                true
        );

        // Add product to Customer A's cart
        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType("application/json")
                        .content("""
                            {"productId": %d, "quantity": 1}
                            """.formatted(product.getId())))
                .andExpect(status().isCreated());

        // Add product to Customer B's cart
        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                        .contentType("application/json")
                        .content("""
                            {"productId": %d, "quantity": 1}
                            """.formatted(product.getId())))
                .andExpect(status().isCreated());

        String key = "shared-customer-key-001";

        // Customer A checkout
        mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .header("Idempotency-Key", key))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(customerA.getId()));

        // Customer B checkout using the same key
        mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                        .header("Idempotency-Key", key))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(customerB.getId()));

        // Each customer must have exactly one order
        assertEquals(1, orderRepository.findByUserId(customerA.getId()).size());
        assertEquals(1, orderRepository.findByUserId(customerB.getId()).size());

        // Each customer must have an independent idempotency record
        assertTrue(
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(customerA.getId(), key)
                        .isPresent()
        );

        assertTrue(
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(customerB.getId(), key)
                        .isPresent()
        );

        Product updatedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertEquals(8, updatedProduct.getStockQuantity());
    }

    @Test
    void shouldRejectCheckoutWhenIdempotencyKeyIsMissing() throws Exception {

        User customer = createCustomer(
                "Missing Key Customer",
                "missing.key.customer@example.com"
        );

        String token = generateToken(customer);

        mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isBadRequest());

        assertTrue(
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(
                                customer.getId(),
                                "missing-key-placeholder"
                        )
                        .isEmpty()
        );
    }

    @Test
    void shouldRejectCheckoutWhenIdempotencyKeyIsBlank() throws Exception {

        User customer = createCustomer(
                "Blank Key Customer",
                "blank.key.customer@example.com"
        );

        String token = generateToken(customer);

        mockMvc.perform(post("/api/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", "   "))
                .andExpect(status().isBadRequest());

        assertTrue(
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(customer.getId(), "   ")
                        .isEmpty()
        );
    }

    @Test
    void shouldCreateOnlyOneOrderForConcurrentCheckoutRequests() throws Exception {

        User customer = createCustomer(
                "Concurrent Checkout Customer",
                "concurrent.checkout.customer@example.com"
        );

        String token = generateToken(customer);

        Product product = createProduct(
                "Concurrent Checkout Product",
                new BigDecimal("1000.00"),
                10,
                true
        );

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content("""
                            {"productId": %d, "quantity": 2}
                            """.formatted(product.getId())))
                .andExpect(status().isCreated());

        String key = "concurrent-checkout-001";

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startSignal = new CountDownLatch(1);

        try {
            java.util.concurrent.Callable<String> checkoutRequest = () -> {

                startSignal.await();

                return mockMvc.perform(post("/api/checkout")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                                .header("Idempotency-Key", key))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
            };

            Future<String> firstRequest = executor.submit(checkoutRequest);
            Future<String> secondRequest = executor.submit(checkoutRequest);

            // Release both requests together
            startSignal.countDown();

            String firstResponse = firstRequest.get(30, TimeUnit.SECONDS);
            String secondResponse = secondRequest.get(30, TimeUnit.SECONDS);

            // Both requests must return the same order
            assertEquals(firstResponse, secondResponse);

        } finally {
            executor.shutdownNow();
        }

        // Only one order should exist
        assertEquals(
                1,
                orderRepository.findByUserId(customer.getId()).size()
        );

        // Inventory must be deducted only once
        Product updatedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertEquals(8, updatedProduct.getStockQuantity());

        // Only one idempotency record should exist
        assertTrue(
                checkoutIdempotencyRepository
                        .findByUserIdAndIdempotencyKey(customer.getId(), key)
                        .isPresent()
        );
    }



}
