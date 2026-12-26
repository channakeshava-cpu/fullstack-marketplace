
package com.example.ecommerce.auth;

import com.example.ecommerce.config.PostgresTestContainerConfiguration;
import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.RoleRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.service.JwtService;

import org.junit.jupiter.api.Test;
import java.util.Date;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestContainerConfiguration.class)
class JwtSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private JwtService jwtService;

    private User createUser(String name, String email, String roleName) {

        Role role = roleRepository.findByName(roleName)
                .orElseThrow();

        User user = new User(
                name,
                email,
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        user.addRole(role);

        return userRepository.saveAndFlush(user);
    }

    private String generateToken(User user, String roleName) {

        return jwtService.generateToken(
                user.getId(),
                user.getEmail(),
                Set.of(roleName)
        );
    }

    // 1. Request without JWT
    @Test
    void shouldRejectRequestWithoutToken() throws Exception {

        mockMvc.perform(get("/api/seller/test"))
                .andExpect(status().isUnauthorized());
    }

    // 2. Request with invalid JWT
    @Test
    void shouldRejectInvalidJwt() throws Exception {

        mockMvc.perform(get("/api/seller/test")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer invalid.jwt.token"
                        ))
                .andExpect(status().isUnauthorized());
    }

    // 3. Valid CUSTOMER token on customer-authorized endpoint
    @Test
    void shouldAllowCustomerToRegisterAsSeller() throws Exception {

        User customer = createUser(
                "JWT Customer",
                "jwt.customer@example.com",
                "CUSTOMER"
        );

        String token = generateToken(customer, "CUSTOMER");

        mockMvc.perform(get("/api/orders/user/" + customer.getId())
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isOk());
    }

    // 4. CUSTOMER must not access ADMIN endpoint
    @Test
    void shouldForbidCustomerFromAdminEndpoint() throws Exception {

        User customer = createUser(
                "JWT Customer Admin Test",
                "jwt.customer.admin@example.com",
                "CUSTOMER"
        );

        String token = generateToken(customer, "CUSTOMER");

        mockMvc.perform(get("/api/orders")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isForbidden());
    }

    // 5. ADMIN must access ADMIN endpoint
    @Test
    void shouldAllowAdminToAccessAdminEndpoint() throws Exception {

        User admin = createUser(
                "JWT Admin",
                "jwt.admin@example.com",
                "ADMIN"
        );

        String token = generateToken(admin, "ADMIN");

        mockMvc.perform(get("/api/orders")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isOk());
    }

    // 6. SELLER must access seller endpoint
    @Test
    void shouldAllowSellerToAccessSellerEndpoint() throws Exception {

        User seller = createUser(
                "JWT Seller",
                "jwt.seller@example.com",
                "SELLER"
        );

        String token = generateToken(seller, "SELLER");

        mockMvc.perform(get("/api/seller/test")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isOk());
    }

    // 7. SELLER must not access ADMIN endpoint
    @Test
    void shouldForbidSellerFromAdminEndpoint() throws Exception {

        User seller = createUser(
                "JWT Seller Admin Test",
                "jwt.seller.admin@example.com",
                "SELLER"
        );

        String token = generateToken(seller, "SELLER");

        mockMvc.perform(get("/api/orders")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectExpiredJwt() throws Exception {

        User seller = createUser(
                "Expired JWT Seller",
                "expired.jwt.seller@example.com",
                "SELLER"
        );

        String expiredToken = generateExpiredToken(seller, "SELLER");

        mockMvc.perform(get("/api/seller/test")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + expiredToken
                        ))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectOldTokenAfterSellerRoleRevocation() throws Exception {

        User seller = createUser(
                "Revocation Test Seller",
                "revocation.seller@example.com",
                "SELLER"
        );

        String token = generateToken(seller, "SELLER");

        // Before role revocation: access should succeed.
        mockMvc.perform(get("/api/seller/test")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isOk());

        // Remove SELLER role from the database.
        User existingUser = userRepository
                .findByEmail(seller.getEmail())
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        existingUser.removeRole(sellerRole);

        userRepository.saveAndFlush(existingUser);

        User updatedUser = userRepository
                .findByEmail(seller.getEmail())
                .orElseThrow();

        assertFalse(
                updatedUser.getRoles().stream()
                        .anyMatch(role -> role.getName().equals("SELLER")),
                "SELLER role should be removed from the database"
        );

        // Reuse the exact same JWT after role revocation.
        mockMvc.perform(get("/api/seller/test")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isForbidden());
    }

    private String generateExpiredToken(User user, String roleName) {

        return jwtService.generateExpiredToken(
                user.getId(),
                user.getEmail(),
                Set.of(roleName)
        );
    }


}
