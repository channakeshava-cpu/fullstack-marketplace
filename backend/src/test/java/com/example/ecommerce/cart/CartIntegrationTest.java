
package com.example.ecommerce.cart;

import com.example.ecommerce.config.PostgresTestContainerConfiguration;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.repository.*;
import com.example.ecommerce.service.JwtService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestContainerConfiguration.class)
class CartIntegrationTest {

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
                        "Cart Test Category" + name,
                        "Category for cart integration testing"
                )
        );

        Product product = new Product(
                name,
                "Product created for cart integration testing",
                price,
                stockQuantity,
                active
        );

        product.setCategory(category);

        return productRepository.saveAndFlush(product);
    }


    @Test
    void shouldCreateAndReturnEmptyCartForCustomer() throws Exception {

        // 1. Create customer
        User customer = createCustomer(
                "Cart Integration Customer",
                "cart.integration.customer@example.com"
        );

        // 2. Generate JWT
        String token = generateToken(customer);

        // 3. Request cart
        mockMvc.perform(get("/api/cart")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartId").isNumber())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalAmount").value(0));

        // 4. Verify cart persisted in database
        Cart savedCart = cartRepository
                .findByUserId(customer.getId())
                .orElseThrow();

        assertNotNull(savedCart.getId());

        assertEquals(
                customer.getId(),
                savedCart.getUser().getId()
        );

        assertEquals(
                0L,
                cartItemRepository.countByCartId(savedCart.getId())
        );
    }

    @Test
    void shouldAddProductToCart() throws Exception {
        User customer = createCustomer(
                "Cart Add Customer",
                "cart.add.customer@example.com"
        );

        Product product = createProduct(
                "Cart Test Mouse",
                new BigDecimal("1299.00"),
                20,
                true
        );

        String token = generateToken(customer);

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "productId": %d,
                                "quantity": 2
                            }
                            """.formatted(product.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].productId").value(product.getId()))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].subtotal").value(2598.00))
                .andExpect(jsonPath("$.totalAmount").value(2598.00));

        Cart savedCart = cartRepository.findByUserId(customer.getId())
                .orElseThrow();

        assertEquals(
                1L,
                cartItemRepository.countByCartId(savedCart.getId())
        );

        Product savedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertEquals(20, savedProduct.getStockQuantity());
    }

    @Test
    void shouldMergeDuplicateProductsInCart() throws Exception {
        User customer = createCustomer(
                "Cart Merge Customer",
                "cart.merge.customer@example.com"
        );

        Product product = createProduct(
                "Cart Merge Mouse",
                new BigDecimal("1000.00"),
                20,
                true
        );

        String token = generateToken(customer);

        String firstRequest = """
            {
                "productId": %d,
                "quantity": 2
            }
            """.formatted(product.getId());

        String secondRequest = """
            {
                "productId": %d,
                "quantity": 3
            }
            """.formatted(product.getId());

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstRequest))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondRequest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(5))
                .andExpect(jsonPath("$.items[0].subtotal").value(5000.00))
                .andExpect(jsonPath("$.totalAmount").value(5000.00));

        Cart savedCart = cartRepository.findByUserId(customer.getId())
                .orElseThrow();

        assertEquals(
                1L,
                cartItemRepository.countByCartId(savedCart.getId())
        );
    }
    @Test
    void shouldRejectQuantityExceedingAvailableStock() throws Exception {
        User customer = createCustomer(
                "Cart Stock Customer",
                "cart.stock.customer@example.com"
        );

        Product product = createProduct(
                "Limited Stock Product",
                new BigDecimal("500.00"),
                5,
                true
        );

        String token = generateToken(customer);

        String initialRequest = """
            {
                "productId": %d,
                "quantity": 3
            }
            """.formatted(product.getId());

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initialRequest))
                .andExpect(status().isCreated());

        String excessiveRequest = """
            {
                "productId": %d,
                "quantity": 3
            }
            """.formatted(product.getId());

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(excessiveRequest))
                .andExpect(status().isConflict());

        Cart savedCart = cartRepository.findByUserId(customer.getId())
                .orElseThrow();

        assertEquals(
                1L,
                cartItemRepository.countByCartId(savedCart.getId())
        );

        CartItem savedItem = cartItemRepository
                .findByCartIdAndProductId(savedCart.getId(), product.getId())
                .orElseThrow();

        assertEquals(3, savedItem.getQuantity());

        Product savedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertEquals(5, savedProduct.getStockQuantity());
    }

    @Test
    void shouldUpdateCartItemQuantity() throws Exception {
        User customer = createCustomer(
                "Cart Update Customer",
                "cart.update.customer@example.com"
        );

        Product product = createProduct(
                "Cart Update Product",
                new BigDecimal("750.00"),
                20,
                true
        );

        String token = generateToken(customer);

        String addRequest = """
            {
                "productId": %d,
                "quantity": 2
            }
            """.formatted(product.getId());

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addRequest))
                .andExpect(status().isCreated());

        Cart cart = cartRepository.findByUserId(customer.getId())
                .orElseThrow();

        CartItem cartItem = cartItemRepository
                .findByCartIdAndProductId(cart.getId(), product.getId())
                .orElseThrow();

        mockMvc.perform(put("/api/cart/items/" + cartItem.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "quantity": 5
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(5))
                .andExpect(jsonPath("$.items[0].subtotal").value(3750.00))
                .andExpect(jsonPath("$.totalAmount").value(3750.00));

        CartItem updatedItem = cartItemRepository
                .findByCartIdAndProductId(cart.getId(), product.getId())
                .orElseThrow();

        assertEquals(5, updatedItem.getQuantity());
    }

    @Test
    void shouldRemoveCartItem() throws Exception {
        User customer = createCustomer(
                "Cart Remove Customer",
                "cart.remove.customer@example.com"
        );

        Product product = createProduct(
                "Cart Remove Product",
                new BigDecimal("800.00"),
                15,
                true
        );

        String token = generateToken(customer);

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "productId": %d,
                                "quantity": 2
                            }
                            """.formatted(product.getId())))
                .andExpect(status().isCreated());

        Cart cart = cartRepository.findByUserId(customer.getId())
                .orElseThrow();

        CartItem cartItem = cartItemRepository
                .findByCartIdAndProductId(cart.getId(), product.getId())
                .orElseThrow();

        mockMvc.perform(delete("/api/cart/items/" + cartItem.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalAmount").value(0));

        assertEquals(
                0L,
                cartItemRepository.countByCartId(cart.getId())
        );
    }

    @Test
    void shouldClearEntireCart() throws Exception {
        User customer = createCustomer(
                "Cart Clear Customer",
                "cart.clear.customer@example.com"
        );

        Product product1 = createProduct(
                "Cart Clear Product One",
                new BigDecimal("500.00"),
                20,
                true
        );

        Product product2 = createProduct(
                "Cart Clear Product Two",
                new BigDecimal("700.00"),
                20,
                true
        );

        String token = generateToken(customer);

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "productId": %d,
                                "quantity": 2
                            }
                            """.formatted(product1.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "productId": %d,
                                "quantity": 3
                            }
                            """.formatted(product2.getId())))
                .andExpect(status().isCreated());

        Cart cart = cartRepository.findByUserId(customer.getId())
                .orElseThrow();

        assertEquals(2L, cartItemRepository.countByCartId(cart.getId()));

        mockMvc.perform(delete("/api/cart")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalAmount").value(0));

        assertEquals(
                0L,
                cartItemRepository.countByCartId(cart.getId())
        );

        assertTrue(cartRepository.existsById(cart.getId()));
    }

    @Test
    void shouldRejectZeroQuantity() throws Exception {
        User customer = createCustomer(
                "Cart Validation Customer",
                "cart.validation.customer@example.com"
        );

        Product product = createProduct(
                "Cart Validation Product",
                new BigDecimal("500.00"),
                10,
                true
        );

        String token = generateToken(customer);

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "productId": %d,
                                "quantity": 0
                            }
                            """.formatted(product.getId())))
                .andExpect(status().isBadRequest());

        assertTrue(
                cartRepository.findByUserId(customer.getId()).isEmpty()
        );
    }

    @Test
    void shouldRejectNonexistentProduct() throws Exception {
        User customer = createCustomer(
                "Cart Missing Product Customer",
                "cart.missing.product@example.com"
        );

        String token = generateToken(customer);

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "productId": 999999,
                                "quantity": 1
                            }
                            """))
                .andExpect(status().isNotFound());

        assertTrue(
                cartRepository.findByUserId(customer.getId()).isEmpty()
        );
    }

    @Test
    void shouldRejectInactiveProduct() throws Exception {
        User customer = createCustomer(
                "Cart Inactive Customer",
                "cart.inactive.customer@example.com"
        );

        Product product = createProduct(
                "Inactive Cart Product",
                new BigDecimal("999.00"),
                10,
                false
        );

        String token = generateToken(customer);

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "productId": %d,
                                "quantity": 1
                            }
                            """.formatted(product.getId())))
                .andExpect(status().isConflict());

        assertTrue(
                cartRepository.findByUserId(customer.getId()).isEmpty()
        );
    }

    @Test
    void shouldKeepCustomerCartsIsolated() throws Exception {
        User customerA = createCustomer(
                "Cart Isolation Customer A",
                "cart.isolation.a@example.com"
        );

        User customerB = createCustomer(
                "Cart Isolation Customer B",
                "cart.isolation.b@example.com"
        );

        Product product = createProduct(
                "Cart Isolation Product",
                new BigDecimal("1200.00"),
                20,
                true
        );

        String tokenA = generateToken(customerA);
        String tokenB = generateToken(customerB);

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "productId": %d,
                                "quantity": 2
                            }
                            """.formatted(product.getId())))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/cart")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalAmount").value(0));

        Cart cartA = cartRepository.findByUserId(customerA.getId())
                .orElseThrow();

        Cart cartB = cartRepository.findByUserId(customerB.getId())
                .orElseThrow();

        assertNotEquals(cartA.getId(), cartB.getId());

        assertEquals(
                1L,
                cartItemRepository.countByCartId(cartA.getId())
        );

        assertEquals(
                0L,
                cartItemRepository.countByCartId(cartB.getId())
        );
    }

    @Test
    void shouldRejectUnauthenticatedCartAccess() throws Exception {

        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "productId": 1,
                                "quantity": 1
                            }
                            """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/cart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectAdminAccessToCustomerCart() throws Exception {
        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User admin = new User(
                "Cart Admin",
                "cart.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        admin.addRole(adminRole);
        admin = userRepository.saveAndFlush(admin);

        String token = jwtService.generateToken(
                admin.getId(),
                admin.getEmail(),
                Set.of("ADMIN")
        );

        mockMvc.perform(get("/api/cart")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        assertTrue(cartRepository.findByUserId(admin.getId()).isEmpty());
    }





}
