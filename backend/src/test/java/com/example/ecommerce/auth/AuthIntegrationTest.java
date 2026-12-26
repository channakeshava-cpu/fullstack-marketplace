
package com.example.ecommerce.auth;

import com.example.ecommerce.config.PostgresTestContainerConfiguration;
import com.example.ecommerce.repository.UserRepository;


import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;


import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestContainerConfiguration.class)
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;



    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // 1. Successful customer registration
    @Test
    void shouldRegisterCustomerSuccessfully() throws Exception {

        String request = """
                {
                    "name": "Integration Customer",
                    "email": "integration.customer@example.com",
                    "password": "SecurePass123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email")
                        .value("integration.customer@example.com"))
                .andExpect(jsonPath("$.roles[0]")
                        .value("CUSTOMER"));

        var user = userRepository
                .findByEmail("integration.customer@example.com")
                .orElseThrow();

        // Password must not be stored as plaintext
        assertNotEquals("SecurePass123", user.getPassword());

        // Verify BCrypt password
        assertTrue(passwordEncoder.matches(
                "SecurePass123",
                user.getPassword()
        ));

        // Verify CUSTOMER role
        assertEquals(1, user.getRoles().size());
        assertEquals(
                "CUSTOMER",
                user.getRoles().iterator().next().getName()
        );
    }

    // 2. Duplicate email registration
    @Test
    void shouldRejectDuplicateEmail() throws Exception {

        String request = """
                {
                    "name": "Duplicate Customer",
                    "email": "duplicate.customer@example.com",
                    "password": "SecurePass123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Email already registered"));
    }

    // 3. Invalid registration data
    @Test
    void shouldRejectInvalidRegistrationData() throws Exception {

        String request = """
                {
                    "name": "",
                    "email": "invalid-email",
                    "password": "123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());
    }

    // 4. Successful login and JWT generation
    @Test
    void shouldLoginSuccessfullyAndReturnJwt() throws Exception {

        String registrationRequest = """
            {
                "name": "Login Customer",
                "email": "login.customer@example.com",
                "password": "SecurePass123"
            }
            """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationRequest))
                .andExpect(status().isCreated());

        String loginRequest = """
            {
                "email": "login.customer@example.com",
                "password": "SecurePass123"
            }
            """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    // 5. Incorrect password
    @Test
    void shouldRejectIncorrectPassword() throws Exception {

        String registrationRequest = """
                {
                    "name": "Wrong Password Customer",
                    "email": "wrong.password@example.com",
                    "password": "CorrectPass123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationRequest))
                .andExpect(status().isCreated());

        String loginRequest = """
                {
                    "email": "wrong.password@example.com",
                    "password": "IncorrectPass123"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Invalid email or password"));
    }

    // 6. Unknown email
    @Test
    void shouldRejectUnknownEmail() throws Exception {

        String loginRequest = """
                {
                    "email": "unknown.customer@example.com",
                    "password": "SecurePass123"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Invalid email or password"));
    }
}
