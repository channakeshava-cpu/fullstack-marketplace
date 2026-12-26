package com.example.ecommerce.product;

import com.example.ecommerce.config.PostgresTestContainerConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.repository.*;
import com.example.ecommerce.service.JwtService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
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
class ProductOwnershipIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private SellerRepository sellerRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private JwtService jwtService;

    @Test
    void shouldAllowApprovedSellerToCreateProduct() throws Exception {

        // 1. Get CUSTOMER and SELLER roles
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        // 2. Create seller user
        User sellerUser = new User(
                "Product Test Seller",
                "product.test.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);

        sellerUser = userRepository.saveAndFlush(sellerUser);

        // 3. Create approved seller profile
        Seller seller = new Seller(
                sellerUser,
                "Product Test Store"
        );

        seller.setStatus(SellerStatus.APPROVED);

        seller = sellerRepository.saveAndFlush(seller);

        Long sellerId = seller.getId();

        // 4. Create category
        Category category = new Category(
                "Integration Electronics",
                "Electronics for integration testing"
        );

        category = categoryRepository.saveAndFlush(category);

        Long categoryId = category.getId();

        // 5. Generate seller JWT
        String token = jwtService.generateToken(
                sellerUser.getId(),
                sellerUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        // 6. Prepare product request
        String productRequest = """
            {
                "name": "Integration Test Laptop",
                "description": "Laptop created during integration testing",
                "price": 55000.00,
                "stockQuantity": 10,
                "active": true,
                "categoryId": %d
            }
            """.formatted(categoryId);

        // 7. Create product through HTTP
        String response = mockMvc.perform(post("/api/products")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
                        .contentType("application/json")
                        .content(productRequest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name")
                        .value("Integration Test Laptop"))
                .andExpect(jsonPath("$.price")
                        .value(55000.00))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 8. Extract product ID
        Long productId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(response)
                .get("id")
                .asLong();

        // 9. Verify product ownership in PostgreSQL
        Product savedProduct = productRepository.findById(productId)
                .orElseThrow();

        assertNotNull(savedProduct.getSeller());

        assertEquals(
                sellerId,
                savedProduct.getSeller().getId()
        );

        assertEquals(
                categoryId,
                savedProduct.getCategory().getId()
        );
    }

    @Test
    void shouldForbidSellerFromUpdatingAnotherSellersProduct() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        // 1. Create Seller A
        User sellerAUser = new User(
                "Seller A",
                "ownership.seller.a@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerAUser.addRole(customerRole);
        sellerAUser.addRole(sellerRole);
        sellerAUser = userRepository.saveAndFlush(sellerAUser);

        Seller sellerA = new Seller(sellerAUser, "Ownership Store A");
        sellerA.setStatus(SellerStatus.APPROVED);
        sellerA = sellerRepository.saveAndFlush(sellerA);

        // 2. Create Seller B
        User sellerBUser = new User(
                "Seller B",
                "ownership.seller.b@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerBUser.addRole(customerRole);
        sellerBUser.addRole(sellerRole);
        sellerBUser = userRepository.saveAndFlush(sellerBUser);

        Seller sellerB = new Seller(sellerBUser, "Ownership Store B");
        sellerB.setStatus(SellerStatus.APPROVED);
        sellerB = sellerRepository.saveAndFlush(sellerB);

        // 3. Create category
        Category category = categoryRepository.saveAndFlush(
                new Category(
                        "Ownership Test Category",
                        "Category for ownership testing"
                )
        );

        // 4. Create Product B owned by Seller B
        Product productB = new Product(
                "Seller B Original Product",
                "Original description",
                new BigDecimal("1000.00"),
                20,
                true
        );

        productB.setCategory(category);
        productB.setSeller(sellerB);

        productB = productRepository.saveAndFlush(productB);

        Long productBId = productB.getId();

        // 5. Generate Seller A token
        String sellerAToken = jwtService.generateToken(
                sellerAUser.getId(),
                sellerAUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        // 6. Seller A attempts to update Seller B's product
        String updateRequest = """
            {
                "name": "Unauthorized Updated Product",
                "description": "Seller A is trying to modify Seller B product",
                "price": 500.00,
                "stockQuantity": 5,
                "active": true,
                "categoryId": %d
            }
            """.formatted(category.getId());

        mockMvc.perform(put("/api/products/" + productBId)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + sellerAToken
                        )
                        .contentType("application/json")
                        .content(updateRequest))
                .andExpect(status().isForbidden());

        // 7. Verify Product B remains unchanged
        Product unchangedProduct = productRepository
                .findById(productBId)
                .orElseThrow();

        assertEquals(
                "Seller B Original Product",
                unchangedProduct.getName()
        );

        assertEquals(
                new BigDecimal("1000.00"),
                unchangedProduct.getPrice()
        );

        assertEquals(
                sellerB.getId(),
                unchangedProduct.getSeller().getId()
        );
    }

    @Test
    void shouldForbidSellerFromDeletingAnotherSellersProduct() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        // 1. Create Seller A
        User sellerAUser = new User(
                "Delete Test Seller A",
                "delete.seller.a@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerAUser.addRole(customerRole);
        sellerAUser.addRole(sellerRole);
        sellerAUser = userRepository.saveAndFlush(sellerAUser);

        Seller sellerA = new Seller(
                sellerAUser,
                "Delete Test Store A"
        );

        sellerA.setStatus(SellerStatus.APPROVED);
        sellerA = sellerRepository.saveAndFlush(sellerA);

        // 2. Create Seller B
        User sellerBUser = new User(
                "Delete Test Seller B",
                "delete.seller.b@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerBUser.addRole(customerRole);
        sellerBUser.addRole(sellerRole);
        sellerBUser = userRepository.saveAndFlush(sellerBUser);

        Seller sellerB = new Seller(
                sellerBUser,
                "Delete Test Store B"
        );

        sellerB.setStatus(SellerStatus.APPROVED);
        sellerB = sellerRepository.saveAndFlush(sellerB);

        // 3. Create category
        Category category = categoryRepository.saveAndFlush(
                new Category(
                        "Delete Test Category",
                        "Category for deletion testing"
                )
        );

        // 4. Create product owned by Seller B
        Product product = new Product(
                "Seller B Protected Product",
                "This product must not be deleted by Seller A",
                new BigDecimal("2500.00"),
                15,
                true
        );

        product.setCategory(category);
        product.setSeller(sellerB);

        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        // 5. Generate Seller A token
        String sellerAToken = jwtService.generateToken(
                sellerAUser.getId(),
                sellerAUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        // 6. Seller A attempts deletion
        mockMvc.perform(delete("/api/products/" + productId)
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + sellerAToken
                        ))
                .andExpect(status().isForbidden());

        // 7. Verify product still exists
        Product savedProduct = productRepository
                .findById(productId)
                .orElseThrow();

        assertEquals(
                "Seller B Protected Product",
                savedProduct.getName()
        );

        assertEquals(
                sellerB.getId(),
                savedProduct.getSeller().getId()
        );
    }

    @Test
    void shouldAllowSellerToUpdateOwnProduct() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        User sellerUser = new User(
                "Own Product Seller",
                "own.product.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(sellerUser, "Own Product Store");
        seller.setStatus(SellerStatus.APPROVED);
        seller = sellerRepository.saveAndFlush(seller);

        Category category = categoryRepository.saveAndFlush(
                new Category("Own Product Category", "Testing own product update")
        );

        Product product = new Product(
                "Original Product Name",
                "Original description",
                new BigDecimal("1000.00"),
                10,
                true
        );

        product.setCategory(category);
        product.setSeller(seller);
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String token = jwtService.generateToken(
                sellerUser.getId(),
                sellerUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        String requestBody = """
            {
                "name": "Updated Product Name",
                "description": "Updated description",
                "price": 1500.00,
                "stockQuantity": 20,
                "active": true,
                "categoryId": %d
            }
            """.formatted(category.getId());

        mockMvc.perform(put("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Product Name"));

        Product updatedProduct = productRepository.findById(productId)
                .orElseThrow();

        assertEquals("Updated Product Name", updatedProduct.getName());
        assertEquals(new BigDecimal("1500.00"), updatedProduct.getPrice());
        assertEquals(20, updatedProduct.getStockQuantity());
        assertEquals(seller.getId(), updatedProduct.getSeller().getId());
    }

    @Test
    void shouldAllowSellerToDeleteOwnProduct() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        User sellerUser = new User(
                "Delete Own Seller",
                "delete.own.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(sellerUser, "Delete Own Store");
        seller.setStatus(SellerStatus.APPROVED);
        seller = sellerRepository.saveAndFlush(seller);

        Category category = categoryRepository.saveAndFlush(
                new Category("Delete Own Category", "Testing own product deletion")
        );

        Product product = new Product(
                "Seller Own Deletion Product",
                "Product owned by this seller",
                new BigDecimal("1200.00"),
                10,
                true
        );

        product.setCategory(category);
        product.setSeller(seller);
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String token = jwtService.generateToken(
                sellerUser.getId(),
                sellerUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        mockMvc.perform(delete("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        assertFalse(productRepository.existsById(productId));
    }

    @Test
    void shouldForbidSellerFromModifyingLegacyProduct() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        User sellerUser = new User(
                "Legacy Test Seller",
                "legacy.test.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(sellerUser, "Legacy Test Store");
        seller.setStatus(SellerStatus.APPROVED);
        seller = sellerRepository.saveAndFlush(seller);

        Category category = categoryRepository.saveAndFlush(
                new Category("Legacy Test Category", "Legacy product testing")
        );

        Product legacyProduct = new Product(
                "Legacy Product",
                "Product without seller ownership",
                new BigDecimal("2000.00"),
                10,
                true
        );

        legacyProduct.setCategory(category);
        // Deliberately do not assign a seller.
        legacyProduct = productRepository.saveAndFlush(legacyProduct);

        Long productId = legacyProduct.getId();

        String token = jwtService.generateToken(
                sellerUser.getId(),
                sellerUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        String requestBody = """
            {
                "name": "Attempted Legacy Update",
                "description": "This update must be blocked",
                "price": 2500.00,
                "stockQuantity": 20,
                "active": true,
                "categoryId": %d
            }
            """.formatted(category.getId());

        // Attempt to update the legacy product.
        mockMvc.perform(put("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());

        // Attempt to delete the legacy product.
        mockMvc.perform(delete("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        // Verify legacy product remains unchanged.
        Product savedProduct = productRepository.findById(productId)
                .orElseThrow();

        assertEquals("Legacy Product", savedProduct.getName());
        assertEquals(new BigDecimal("2000.00"), savedProduct.getPrice());
        assertNull(savedProduct.getSeller());
    }

    @Test
    void shouldAllowAdminToUpdateAnotherSellersProduct() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User sellerUser = new User(
                "Admin Update Seller",
                "admin.update.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(sellerUser, "Admin Update Store");
        seller.setStatus(SellerStatus.APPROVED);
        seller = sellerRepository.saveAndFlush(seller);

        User adminUser = new User(
                "Product Admin",
                "product.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        adminUser.addRole(adminRole);
        adminUser = userRepository.saveAndFlush(adminUser);

        Category category = categoryRepository.saveAndFlush(
                new Category("Admin Update Category", "Admin product testing")
        );

        Product product = new Product(
                "Seller Product Before Admin Update",
                "Original description",
                new BigDecimal("3000.00"),
                15,
                true
        );

        product.setCategory(category);
        product.setSeller(seller);
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String adminToken = jwtService.generateToken(
                adminUser.getId(),
                adminUser.getEmail(),
                Set.of("ADMIN")
        );

        String requestBody = """
            {
                "name": "Admin Updated Seller Product",
                "description": "Updated by administrator",
                "price": 3500.00,
                "stockQuantity": 25,
                "active": true,
                "categoryId": %d
            }
            """.formatted(category.getId());

        mockMvc.perform(put("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name")
                        .value("Admin Updated Seller Product"));

        Product updatedProduct = productRepository.findById(productId)
                .orElseThrow();

        assertEquals("Admin Updated Seller Product", updatedProduct.getName());
        assertEquals(new BigDecimal("3500.00"), updatedProduct.getPrice());

        // Admin must not accidentally change the product's owner.
        assertEquals(seller.getId(), updatedProduct.getSeller().getId());
    }

    @Test
    void shouldAllowAdminToDeleteAnotherSellersProduct() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User sellerUser = new User(
                "Admin Delete Seller",
                "admin.delete.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(sellerUser, "Admin Delete Store");
        seller.setStatus(SellerStatus.APPROVED);
        seller = sellerRepository.saveAndFlush(seller);

        User adminUser = new User(
                "Product Delete Admin",
                "product.delete.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        adminUser.addRole(adminRole);
        adminUser = userRepository.saveAndFlush(adminUser);

        Category category = categoryRepository.saveAndFlush(
                new Category("Admin Delete Category", "Admin deletion testing")
        );

        Product product = new Product(
                "Admin Delete Seller Product",
                "Owned by another seller",
                new BigDecimal("4000.00"),
                10,
                true
        );

        product.setCategory(category);
        product.setSeller(seller);
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String adminToken = jwtService.generateToken(
                adminUser.getId(),
                adminUser.getEmail(),
                Set.of("ADMIN")
        );

        mockMvc.perform(delete("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        assertFalse(productRepository.existsById(productId));
    }

    @Test
    void shouldAllowAdminToUpdateLegacyProduct() throws Exception {

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User adminUser = new User(
                "Legacy Product Admin",
                "legacy.product.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        adminUser.addRole(adminRole);
        adminUser = userRepository.saveAndFlush(adminUser);

        Category category = categoryRepository.saveAndFlush(
                new Category("Admin Legacy Category", "Legacy admin testing")
        );

        Product product = new Product(
                "Original Legacy Product",
                "Legacy description",
                new BigDecimal("5000.00"),
                20,
                true
        );

        product.setCategory(category);
        // seller_id remains NULL.
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String adminToken = jwtService.generateToken(
                adminUser.getId(),
                adminUser.getEmail(),
                Set.of("ADMIN")
        );

        String requestBody = """
            {
                "name": "Admin Updated Legacy Product",
                "description": "Updated by administrator",
                "price": 5500.00,
                "stockQuantity": 30,
                "active": true,
                "categoryId": %d
            }
            """.formatted(category.getId());

        mockMvc.perform(put("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name")
                        .value("Admin Updated Legacy Product"));

        Product updatedProduct = productRepository.findById(productId)
                .orElseThrow();

        assertEquals("Admin Updated Legacy Product", updatedProduct.getName());
        assertEquals(new BigDecimal("5500.00"), updatedProduct.getPrice());
        assertNull(updatedProduct.getSeller());
    }

    @Test
    void shouldAllowAdminToDeleteLegacyProduct() throws Exception {

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User adminUser = new User(
                "Legacy Delete Admin",
                "legacy.delete.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        adminUser.addRole(adminRole);
        adminUser = userRepository.saveAndFlush(adminUser);

        Category category = categoryRepository.saveAndFlush(
                new Category("Legacy Delete Category", "Legacy deletion testing")
        );

        Product product = new Product(
                "Legacy Product For Deletion",
                "This product has no seller",
                new BigDecimal("6000.00"),
                10,
                true
        );

        product.setCategory(category);
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String adminToken = jwtService.generateToken(
                adminUser.getId(),
                adminUser.getEmail(),
                Set.of("ADMIN")
        );

        mockMvc.perform(delete("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        assertFalse(productRepository.existsById(productId));
    }

    @Test
    void shouldForbidCustomerFromManagingProducts() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User customer = new User(
                "Product Test Customer",
                "product.test.customer@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        customer.addRole(customerRole);
        customer = userRepository.saveAndFlush(customer);

        Category category = categoryRepository.saveAndFlush(
                new Category("Customer Test Category", "Customer authorization testing")
        );

        Product product = new Product(
                "Protected Product",
                "Customer must not modify this",
                new BigDecimal("1000.00"),
                10,
                true
        );

        product.setCategory(category);
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String customerToken = jwtService.generateToken(
                customer.getId(),
                customer.getEmail(),
                Set.of("CUSTOMER")
        );

        String requestBody = """
            {
                "name": "Customer Attempted Product",
                "description": "This must be blocked",
                "price": 2000.00,
                "stockQuantity": 20,
                "active": true,
                "categoryId": %d
            }
            """.formatted(category.getId());

        // Customer attempts to create a product.
        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());

        // Customer attempts to update an existing product.
        mockMvc.perform(put("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());

        // Customer attempts to delete an existing product.
        mockMvc.perform(delete("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // Verify original product remains unchanged.
        Product savedProduct = productRepository.findById(productId)
                .orElseThrow();

        assertEquals("Protected Product", savedProduct.getName());
        assertEquals(new BigDecimal("1000.00"), savedProduct.getPrice());
    }

    @Test
    void shouldForbidPendingSellerFromManagingProducts() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        User sellerUser = new User(
                "Pending Product Seller",
                "pending.product.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(sellerUser, "Pending Status Product Store");
        seller.setStatus(SellerStatus.PENDING);
        seller = sellerRepository.saveAndFlush(seller);

        Category category = categoryRepository.saveAndFlush(
                new Category("Pending Status Product Category",
                        "Pending seller authorization testing")
        );

        Product product = new Product(
                "Pending Seller Protected Product",
                "Existing product for authorization testing",
                new BigDecimal("1000.00"),
                10,
                true
        );

        product.setCategory(category);
        product.setSeller(seller);
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String token = jwtService.generateToken(
                sellerUser.getId(),
                sellerUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        String requestBody = """
            {
                "name": "Pending Seller Attempt",
                "description": "This must be blocked",
                "price": 2000.00,
                "stockQuantity": 20,
                "active": true,
                "categoryId": %d
            }
            """.formatted(category.getId());

        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        Product savedProduct = productRepository.findById(productId)
                .orElseThrow();

        assertEquals(
                "Pending Seller Protected Product",
                savedProduct.getName()
        );

        assertEquals(
                seller.getId(),
                savedProduct.getSeller().getId()
        );

        Seller savedSeller = sellerRepository.findById(seller.getId())
                .orElseThrow();

        assertEquals(SellerStatus.PENDING, savedSeller.getStatus());
    }

    @Test
    void shouldForbidRejectedSellerFromManagingProducts() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        User sellerUser = new User(
                "Rejected Product Store",
                "rejected.product.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(sellerUser, "Pending Product Store");
        seller.setStatus(SellerStatus.REJECTED);
        seller = sellerRepository.saveAndFlush(seller);

        Category category = categoryRepository.saveAndFlush(
                new Category("Pending Seller Category", "Pending seller testing")
        );

        Product product = new Product(
                "Rejected Seller Protected Product",
                "Existing product for authorization testing",
                new BigDecimal("1000.00"),
                10,
                true
        );

        product.setCategory(category);
        product.setSeller(seller);
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String token = jwtService.generateToken(
                sellerUser.getId(),
                sellerUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        String requestBody = """
                {
                    "name": "Pending Seller Attempt",
                    "description": "This must be blocked",
                    "price": 2000.00,
                    "stockQuantity": 20,
                    "active": true,
                    "categoryId": %d
                }
                """.formatted(category.getId());

        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        Product savedProduct = productRepository.findById(productId)
                .orElseThrow();

        assertEquals(
                "Rejected Seller Protected Product",
                savedProduct.getName()
        );

        assertEquals(seller.getId(), savedProduct.getSeller().getId());

        Seller savedSeller = sellerRepository.findById(seller.getId())
                .orElseThrow();

        assertEquals(SellerStatus.REJECTED, savedSeller.getStatus());
    }

    @Test
    void shouldForbidSuspendedSellerFromManagingProducts() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        User sellerUser = new User(
                "Suspended Product Store",
                "suspended.product.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(sellerUser, "Suspended Status Product Store");
        seller.setStatus(SellerStatus.SUSPENDED);
        seller = sellerRepository.saveAndFlush(seller);

        Category category = categoryRepository.saveAndFlush(
                new Category("Pending SellerProduct  Category",
                        "Pending seller authorization testing")
        );

        Product product = new Product(
                "Suspended Seller Protected Product",
                "Existing product for authorization testing",
                new BigDecimal("1000.00"),
                10,
                true
        );

        product.setCategory(category);
        product.setSeller(seller);
        product = productRepository.saveAndFlush(product);

        Long productId = product.getId();

        String token = jwtService.generateToken(
                sellerUser.getId(),
                sellerUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        String requestBody = """
                {
                    "name": "Pending Seller Attempt",
                    "description": "This must be blocked",
                    "price": 2000.00,
                    "stockQuantity": 20,
                    "active": true,
                    "categoryId": %d
                }
                """.formatted(category.getId());

        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/products/" + productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        Product savedProduct = productRepository.findById(productId)
                .orElseThrow();

        assertEquals("Suspended Seller Protected Product", savedProduct.getName());

        assertEquals(seller.getId(), savedProduct.getSeller().getId());

        Seller savedSeller = sellerRepository.findById(seller.getId())
                .orElseThrow();

        assertEquals(SellerStatus.SUSPENDED, savedSeller.getStatus());
    }
}