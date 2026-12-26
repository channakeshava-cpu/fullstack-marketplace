package com.example.ecommerce.order;

import com.example.ecommerce.config.PostgresTestContainerConfiguration;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.repository.*;
import com.example.ecommerce.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import com.example.ecommerce.entity.Order;


import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestContainerConfiguration.class)
class OrderOwnershipIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;


    private User createUser(String name, String email, String roleName) {

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Role not found: " + roleName));

        String encodedPassword = passwordEncoder.encode("Password@123");

        User user = new User(name, email, encodedPassword);
        user.addRole(role);

        return userRepository.saveAndFlush(user);
    }

    private String generateToken(User user) {

        Set<String> roles = user.getRoles()
                .stream()
                .map(Role::getName)
                .collect(Collectors.toSet());

        return jwtService.generateToken(user.getId(), user.getEmail(), roles);
    }

    private Product createProduct(String suffix) {

        Category category = new Category(
                "Order Test Category " + suffix,
                "Category for order integration testing"
        );

        category = categoryRepository.saveAndFlush(category);

        Product product = new Product(
                "Order Test Product " + suffix,
                "Product for order integration testing",
                new BigDecimal("1500.00"),
                50,
                true
        );

        product.setCategory(category);

        return productRepository.saveAndFlush(product);
    }

    @Test
    void shouldAllowCustomerToCreateOwnOrder() throws Exception {

        User customer = createUser(
                "Order Customer A",
                "order.customer.a@example.com",
                "CUSTOMER"
        );

        String token = generateToken(customer);

        Product product = createProduct("Customer A");

        String requestBody = """
            {
                "items": [
                    {
                        "productId": %d,
                        "quantity": 2
                    }
                ]
            }
            """.formatted(product.getId());

        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(customer.getId()))
                .andExpect(jsonPath("$.status").value("PLACED"));

        Product updatedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertEquals(48, updatedProduct.getStockQuantity());
    }

    @Test
    void shouldForbidCustomerFromViewingAnotherCustomersOrder() throws Exception {

        User customerA = createUser(
                "Order Customer A",
                "order.isolation.a@example.com",
                "CUSTOMER"
        );

        User customerB = createUser(
                "Order Customer B",
                "order.isolation.b@example.com",
                "CUSTOMER"
        );

        Product product = createProduct("Isolation");

        String tokenA = generateToken(customerA);
        String tokenB = generateToken(customerB);

        String requestBody = """
            {
                "items": [
                    {
                        "productId": %d,
                        "quantity": 1
                    }
                ]
            }
            """.formatted(product.getId());

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        Long orderId = Long.parseLong(
                responseBody.replaceAll("(?s).*\"orderId\":\\s*(\\d+).*", "$1")
        );
        mockMvc.perform(get("/api/orders/" + orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldForbidCustomerFromViewingAnotherCustomersOrderHistory() throws Exception {

        User customerA = createUser(
                "History Customer A",
                "order.history.a@example.com",
                "CUSTOMER"
        );

        User customerB = createUser(
                "History Customer B",
                "order.history.b@example.com",
                "CUSTOMER"
        );

        Product product = createProduct("History");

        String tokenA = generateToken(customerA);
        String tokenB = generateToken(customerB);

        String requestBody = """
            {
                "items": [
                    {
                        "productId": %d,
                        "quantity": 1
                    }
                ]
            }
            """.formatted(product.getId());

        mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/orders/user/" + customerA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldForbidCustomerFromCancellingAnotherCustomersOrder() throws Exception {

        User customerA = createUser(
                "Cancel Customer A",
                "order.cancel.a@example.com",
                "CUSTOMER"
        );

        User customerB = createUser(
                "Cancel Customer B",
                "order.cancel.b@example.com",
                "CUSTOMER"
        );

        Product product = createProduct("Cancel");

        String tokenA = generateToken(customerA);
        String tokenB = generateToken(customerB);

        String requestBody = """
            {
                "items": [
                    {
                        "productId": %d,
                        "quantity": 1
                    }
                ]
            }
            """.formatted(product.getId());

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        Long orderId = Long.parseLong(
                responseBody.replaceAll("(?s).*\"orderId\":\\s*(\\d+).*", "$1")
        );

        mockMvc.perform(patch("/api/orders/" + orderId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        Order savedOrder = orderRepository.findById(orderId)
                .orElseThrow();

        assertEquals("PLACED", savedOrder.getStatus());
    }
    @Test
    void shouldAllowCustomerToCancelOwnOrder() throws Exception {

        User customer = createUser(
                "Order Owner",
                "order.owner.cancel@example.com",
                "CUSTOMER"
        );

        String token = generateToken(customer);
        Product product = createProduct("Owner Cancel");

        String requestBody = """
            {
                "items": [
                    {
                        "productId": %d,
                        "quantity": 2
                    }
                ]
            }
            """.formatted(product.getId());

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        Long orderId = Long.parseLong(
                responseBody.replaceAll("(?s).*\"orderId\":\\s*(\\d+).*", "$1")
        );

        mockMvc.perform(patch("/api/orders/" + orderId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        Order savedOrder = orderRepository.findById(orderId).orElseThrow();

        assertEquals("CANCELLED", savedOrder.getStatus());

        Product updatedProduct = productRepository.findById(product.getId())
                .orElseThrow();

        assertEquals(50, updatedProduct.getStockQuantity());
    }
    @Test
    void shouldForbidCustomerFromViewingAllOrders() throws Exception {

        User customer = createUser(
                "Regular Customer",
                "order.all.customer@example.com",
                "CUSTOMER"
        );

        String token = generateToken(customer);

        mockMvc.perform(get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowAdminToViewAllOrders() throws Exception {

        User admin = createUser(
                "Order Admin",
                "order.admin@example.com",
                "ADMIN"
        );

        String token = generateToken(admin);

        mockMvc.perform(get("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void shouldForbidCustomerFromShippingOrder() throws Exception {

        User customer = createUser(
                "Shipping Customer",
                "order.shipping.customer@example.com",
                "CUSTOMER"
        );

        String token = generateToken(customer);
        Product product = createProduct("Shipping");

        String requestBody = """
            {
                "items": [
                    {
                        "productId": %d,
                        "quantity": 1
                    }
                ]
            }
            """.formatted(product.getId());

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        Long orderId = Long.parseLong(
                responseBody.replaceAll("(?s).*\"orderId\":\\s*(\\d+).*", "$1")
        );

        mockMvc.perform(patch("/api/orders/" + orderId + "/ship")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        Order savedOrder = orderRepository.findById(orderId).orElseThrow();

        assertEquals("PLACED", savedOrder.getStatus());
    }

    @Test
    void shouldForbidCustomerFromDeliveringOrder() throws Exception {

        User customer = createUser(
                "Delivery Customer",
                "order.delivery.customer@example.com",
                "CUSTOMER"
        );

        String token = generateToken(customer);
        Product product = createProduct("Delivery");

        String requestBody = """
            {
                "items": [
                    {
                        "productId": %d,
                        "quantity": 1
                    }
                ]
            }
            """.formatted(product.getId());

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        Long orderId = Long.parseLong(
                responseBody.replaceAll("(?s).*\"orderId\":\\s*(\\d+).*", "$1")
        );

        mockMvc.perform(patch("/api/orders/" + orderId + "/deliver")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        Order savedOrder = orderRepository.findById(orderId).orElseThrow();

        assertEquals("PLACED", savedOrder.getStatus());
    }

    @Test
    void shouldAllowAdminToShipOrder() throws Exception {

        User customer = createUser(
                "Shipping Owner",
                "order.shipping.owner@example.com",
                "CUSTOMER"
        );

        User admin = createUser(
                "Shipping Admin",
                "order.shipping.admin@example.com",
                "ADMIN"
        );

        Product product = createProduct("Admin Shipping");

        String customerToken = generateToken(customer);
        String adminToken = generateToken(admin);

        String requestBody = """
            {
                "items": [
                    {
                        "productId": %d,
                        "quantity": 1
                    }
                ]
            }
            """.formatted(product.getId());

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        Long orderId = Long.parseLong(
                responseBody.replaceAll("(?s).*\"orderId\":\\s*(\\d+).*", "$1")
        );

        mockMvc.perform(patch("/api/orders/" + orderId + "/ship")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        Order savedOrder = orderRepository.findById(orderId).orElseThrow();

        assertEquals("SHIPPED", savedOrder.getStatus());
    }

    @Test
    void shouldAllowAdminToDeliverOrder() throws Exception {

        User customer = createUser(
                "Delivery Owner",
                "order.delivery.owner@example.com",
                "CUSTOMER"
        );

        User admin = createUser(
                "Delivery Admin",
                "order.delivery.admin@example.com",
                "ADMIN"
        );

        Product product = createProduct("Admin Delivery");

        String customerToken = generateToken(customer);
        String adminToken = generateToken(admin);

        String requestBody = """
            {
                "items": [
                    {
                        "productId": %d,
                        "quantity": 1
                    }
                ]
            }
            """.formatted(product.getId());

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();

        Long orderId = Long.parseLong(
                responseBody.replaceAll("(?s).*\"orderId\":\\s*(\\d+).*", "$1")
        );

        // Admin ships the order first.
        mockMvc.perform(patch("/api/orders/" + orderId + "/ship")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        // Admin delivers the shipped order.
        mockMvc.perform(patch("/api/orders/" + orderId + "/deliver")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        Order savedOrder = orderRepository.findById(orderId).orElseThrow();

        assertEquals("DELIVERED", savedOrder.getStatus());
    }
}
