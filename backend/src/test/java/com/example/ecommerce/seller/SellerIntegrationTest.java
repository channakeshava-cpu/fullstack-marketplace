package com.example.ecommerce.seller;

import com.example.ecommerce.config.PostgresTestContainerConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import com.example.ecommerce.entity.Seller;
import com.example.ecommerce.repository.SellerRepository;
import com.example.ecommerce.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.entity.Seller;
import com.example.ecommerce.entity.SellerStatus;
import com.example.ecommerce.repository.RoleRepository;
import com.example.ecommerce.service.JwtService;
import org.springframework.http.HttpHeaders;

import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestContainerConfiguration.class)
class SellerIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SellerRepository sellerRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private JwtService jwtService;

    @Test
    void shouldAllowCustomerToRegisterAsSeller() throws Exception {

        // 1. Register a customer
        String registrationRequest = """
            {
                "name": "Seller Test User",
                "email": "seller.integration@example.com",
                "password": "StrongPassword123"
            }
            """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType("application/json")
                        .content(registrationRequest))
                .andExpect(status().isCreated());

        // 2. Login as the customer
        String loginRequest = """
            {
                "email": "seller.integration@example.com",
                "password": "StrongPassword123"
            }
            """;

        String loginResponse = mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content(loginRequest))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = com.fasterxml.jackson.databind.json.JsonMapper
                .builder()
                .build()
                .readTree(loginResponse)
                .get("accessToken")
                .asText();

        // 3. Apply for seller registration
        String sellerRequest = """
            {
                "storeName": "Integration Test Store"
            }
            """;

        mockMvc.perform(post("/api/seller/register")
                        .header("Authorization", "Bearer " + token)
                        .contentType("application/json")
                        .content(sellerRequest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.storeName")
                        .value("Integration Test Store"))
                .andExpect(jsonPath("$.status")
                        .value("PENDING"));

        // 4. Verify the database
        var user = userRepository
                .findByEmail("seller.integration@example.com")
                .orElseThrow();

        Seller seller = sellerRepository
                .findByUserId(user.getId())
                .orElseThrow();

        assertEquals("Integration Test Store", seller.getStoreName());
        assertEquals(
                com.example.ecommerce.entity.SellerStatus.PENDING,
                seller.getStatus()
        );
    }

    @Test
    void shouldAllowAdminToApproveSellerApplication() throws Exception {

        // 1. Create a CUSTOMER
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User customer = new User(
                "Approval Test Customer",
                "approval.customer@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        customer.addRole(customerRole);
        customer = userRepository.saveAndFlush(customer);

        // 2. Create a pending seller application
        Seller seller = new Seller(
                customer,
                "Approval Test Store"
        );

        seller = sellerRepository.saveAndFlush(seller);

        Long sellerId = seller.getId();

        // 3. Create an ADMIN
        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User admin = new User(
                "Approval Test Admin",
                "approval.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        admin.addRole(adminRole);
        admin = userRepository.saveAndFlush(admin);

        // 4. Generate ADMIN JWT
        String adminToken = jwtService.generateToken(
                admin.getId(),
                admin.getEmail(),
                Set.of("ADMIN")
        );

        // 5. Call the approval endpoint
        mockMvc.perform(put(
                        "/api/seller/admin/applications/"
                                + sellerId + "/approve"
                )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + adminToken
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status")
                        .value("APPROVED"));

        // 6. Verify seller status in database
        Seller updatedSeller = sellerRepository.findById(sellerId)
                .orElseThrow();

        assertEquals(
                SellerStatus.APPROVED,
                updatedSeller.getStatus()
        );

        // 7. Verify CUSTOMER role is retained
        User updatedCustomer = userRepository
                .findByEmail("approval.customer@example.com")
                .orElseThrow();

        Set<String> roleNames = updatedCustomer.getRoles()
                .stream()
                .map(Role::getName)
                .collect(java.util.stream.Collectors.toSet());

        assertTrue(roleNames.contains("CUSTOMER"));
        assertTrue(roleNames.contains("SELLER"));
    }

    @Test
    void shouldForbidCustomerFromApprovingSellerApplication() throws Exception {

        // 1. Create a customer
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User customer = new User(
                "Unauthorized Customer",
                "unauthorized.approval@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        customer.addRole(customerRole);
        customer = userRepository.saveAndFlush(customer);

        // 2. Create a pending seller application
        Seller seller = new Seller(
                customer,
                "Unauthorized Test Store"
        );

        seller = sellerRepository.saveAndFlush(seller);

        Long sellerId = seller.getId();

        // 3. Create another customer who will attempt approval
        User attacker = new User(
                "Customer Attempting Approval",
                "attacker.approval@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        attacker.addRole(customerRole);
        attacker = userRepository.saveAndFlush(attacker);

        String customerToken = jwtService.generateToken(
                attacker.getId(),
                attacker.getEmail(),
                Set.of("CUSTOMER")
        );

        // 4. Attempt admin approval as CUSTOMER
        mockMvc.perform(put(
                        "/api/seller/admin/applications/"
                                + sellerId + "/approve"
                )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + customerToken
                        ))
                .andExpect(status().isForbidden());

        // 5. Verify seller application remains PENDING
        Seller unchangedSeller = sellerRepository.findById(sellerId)
                .orElseThrow();

        assertEquals(
                SellerStatus.PENDING,
                unchangedSeller.getStatus()
        );
    }

    @Test
    void shouldAllowAdminToRejectSellerApplication() throws Exception {

        // 1. Create CUSTOMER
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User customer = new User(
                "Rejection Test Customer",
                "rejection.customer@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        customer.addRole(customerRole);
        customer = userRepository.saveAndFlush(customer);

        // 2. Create pending seller application
        Seller seller = new Seller(
                customer,
                "Rejection Test Store"
        );

        seller = sellerRepository.saveAndFlush(seller);

        Long sellerId = seller.getId();

        // 3. Create ADMIN
        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User admin = new User(
                "Rejection Test Admin",
                "rejection.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        admin.addRole(adminRole);
        admin = userRepository.saveAndFlush(admin);

        String adminToken = jwtService.generateToken(
                admin.getId(),
                admin.getEmail(),
                Set.of("ADMIN")
        );

        // 4. Reject application
        mockMvc.perform(put(
                        "/api/seller/admin/applications/"
                                + sellerId + "/reject"
                )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + adminToken
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status")
                        .value("REJECTED"));

        // 5. Verify database
        Seller updatedSeller = sellerRepository.findById(sellerId)
                .orElseThrow();

        assertEquals(
                SellerStatus.REJECTED,
                updatedSeller.getStatus()
        );

        // 6. Verify CUSTOMER role remains unchanged
        User updatedCustomer = userRepository
                .findByEmail("rejection.customer@example.com")
                .orElseThrow();

        Set<String> roleNames = updatedCustomer.getRoles()
                .stream()
                .map(Role::getName)
                .collect(java.util.stream.Collectors.toSet());

        assertTrue(roleNames.contains("CUSTOMER"));
        assertFalse(roleNames.contains("SELLER"));
    }
    @Test
    void shouldSuspendSellerAndRevokeOldJwtAccess() throws Exception {

        // 1. Create CUSTOMER and SELLER roles
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        // 2. Create an approved seller
        User sellerUser = new User(
                "Suspension Test Seller",
                "suspension.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(
                sellerUser,
                "Suspension Test Store"
        );

        seller.setStatus(SellerStatus.APPROVED);
        seller = sellerRepository.saveAndFlush(seller);

        Long sellerId = seller.getId();

        // 3. Generate seller JWT
        String sellerToken = jwtService.generateToken(
                sellerUser.getId(),
                sellerUser.getEmail(),
                Set.of("SELLER", "CUSTOMER")
        );

        // 4. Verify seller access before suspension
        mockMvc.perform(get("/api/seller/test")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + sellerToken
                        ))
                .andExpect(status().isOk());

        // 5. Create ADMIN
        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User admin = new User(
                "Suspension Test Admin",
                "suspension.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        admin.addRole(adminRole);
        admin = userRepository.saveAndFlush(admin);

        String adminToken = jwtService.generateToken(
                admin.getId(),
                admin.getEmail(),
                Set.of("ADMIN")
        );

        // 6. Suspend seller
        mockMvc.perform(put(
                        "/api/seller/admin/applications/"
                                + sellerId + "/suspend"
                )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + adminToken
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status")
                        .value("SUSPENDED"));

        // 7. Verify database status
        Seller updatedSeller = sellerRepository.findById(sellerId)
                .orElseThrow();

        assertEquals(
                SellerStatus.SUSPENDED,
                updatedSeller.getStatus()
        );

        // 8. Verify SELLER role was revoked
        User updatedUser = userRepository
                .findByEmail("suspension.seller@example.com")
                .orElseThrow();

        Set<String> roleNames = updatedUser.getRoles()
                .stream()
                .map(Role::getName)
                .collect(java.util.stream.Collectors.toSet());

        assertTrue(roleNames.contains("CUSTOMER"));
        assertFalse(roleNames.contains("SELLER"));

        // 9. Verify the exact old JWT no longer grants seller access
        mockMvc.perform(get("/api/seller/test")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + sellerToken
                        ))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectApprovalOfAlreadyApprovedSeller() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        User sellerUser = new User(
                "Already Approved Seller",
                "already.approved@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(
                sellerUser,
                "Already Approved Store"
        );

        seller.setStatus(SellerStatus.APPROVED);
        seller = sellerRepository.saveAndFlush(seller);

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User admin = new User(
                "Approval State Admin",
                "approval.state.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        admin.addRole(adminRole);
        admin = userRepository.saveAndFlush(admin);

        String adminToken = jwtService.generateToken(
                admin.getId(),
                admin.getEmail(),
                Set.of("ADMIN")
        );

        mockMvc.perform(put(
                        "/api/seller/admin/applications/"
                                + seller.getId() + "/approve"
                )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + adminToken
                        ))
                .andExpect(status().isConflict());

        Seller unchangedSeller = sellerRepository
                .findById(seller.getId())
                .orElseThrow();

        assertEquals(
                SellerStatus.APPROVED,
                unchangedSeller.getStatus()
        );
    }
    @Test
    void shouldRejectDuplicateSellerApplication() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User customer = new User(
                "Duplicate Seller Customer",
                "duplicate.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        customer.addRole(customerRole);
        customer = userRepository.saveAndFlush(customer);

        Long customerId = customer.getId();

        // Existing seller profile
        Seller existingSeller = new Seller(
                customer,
                "Existing Duplicate Store"
        );

        sellerRepository.saveAndFlush(existingSeller);

        // Generate customer JWT
        String token = jwtService.generateToken(
                customer.getId(),
                customer.getEmail(),
                Set.of("CUSTOMER")
        );

        // Attempt a second application
        String request = """
            {
                "storeName": "Second Duplicate Store"
            }
            """;

        mockMvc.perform(post("/api/seller/register")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isConflict());

        // Verify only one seller profile exists
        assertEquals(
                1,
                sellerRepository.findAllByOrderByCreatedAtDesc()
                        .stream()
                        .filter(s -> s.getUser().getId()
                                .equals(customerId))
                        .count()
        );
    }

    @Test
    void shouldRejectDuplicateStoreName() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        // Create first customer
        User firstCustomer = new User(
                "First Store Owner",
                "first.store@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        firstCustomer.addRole(customerRole);
        firstCustomer = userRepository.saveAndFlush(firstCustomer);

        String firstToken = jwtService.generateToken(
                firstCustomer.getId(),
                firstCustomer.getEmail(),
                Set.of("CUSTOMER")
        );

        // First customer registers the store
        String firstRequest = """
            {
                "storeName": "Unique Store Name"
            }
            """;

        mockMvc.perform(post("/api/seller/register")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + firstToken)
                        .contentType("application/json")
                        .content(firstRequest))
                .andExpect(status().isCreated());

        // Create second customer
        User secondCustomer = new User(
                "Second Store Owner",
                "second.store@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        secondCustomer.addRole(customerRole);
        secondCustomer = userRepository.saveAndFlush(secondCustomer);

        String secondToken = jwtService.generateToken(
                secondCustomer.getId(),
                secondCustomer.getEmail(),
                Set.of("CUSTOMER")
        );

        // Second customer attempts the same store name
        String secondRequest = """
            {
                "storeName": "Unique Store Name"
            }
            """;

        mockMvc.perform(post("/api/seller/register")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondToken)
                        .contentType("application/json")
                        .content(secondRequest))
                .andExpect(status().isBadRequest());

        // Verify only one store with this name exists
        assertTrue(sellerRepository.existsByStoreName("Unique Store Name"));
    }

    @Test
    void shouldReturnOnlyPendingSellerApplicationsToAdmin() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        // Create pending seller
        User pendingUser = new User(
                "Pending Seller User",
                "pending.list@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        pendingUser.addRole(customerRole);
        pendingUser = userRepository.saveAndFlush(pendingUser);

        Seller pendingSeller = new Seller(
                pendingUser,
                "Pending List Store"
        );

        pendingSeller = sellerRepository.saveAndFlush(pendingSeller);

        // Create approved seller
        User approvedUser = new User(
                "Approved Seller User",
                "approved.list@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        approvedUser.addRole(customerRole);
        approvedUser = userRepository.saveAndFlush(approvedUser);

        Seller approvedSeller = new Seller(
                approvedUser,
                "Approved List Store"
        );

        approvedSeller.setStatus(SellerStatus.APPROVED);
        sellerRepository.saveAndFlush(approvedSeller);

        // Create rejected seller
        User rejectedUser = new User(
                "Rejected Seller User",
                "rejected.list@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        rejectedUser.addRole(customerRole);
        rejectedUser = userRepository.saveAndFlush(rejectedUser);

        Seller rejectedSeller = new Seller(
                rejectedUser,
                "Rejected List Store"
        );

        rejectedSeller.setStatus(SellerStatus.REJECTED);
        sellerRepository.saveAndFlush(rejectedSeller);

        // Create ADMIN
        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User admin = new User(
                "Pending List Admin",
                "pending.list.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        admin.addRole(adminRole);
        admin = userRepository.saveAndFlush(admin);

        String adminToken = jwtService.generateToken(
                admin.getId(),
                admin.getEmail(),
                Set.of("ADMIN")
        );

        // Request pending applications
        mockMvc.perform(get("/api/seller/admin/applications/pending")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + adminToken
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'pending.list@example.com')]")
                        .exists())
                .andExpect(jsonPath("$[?(@.email == 'approved.list@example.com')]")
                        .doesNotExist())
                .andExpect(jsonPath("$[?(@.email == 'rejected.list@example.com')]")
                        .doesNotExist());
    }

    @Test
    void shouldForbidCustomerFromViewingPendingApplications() throws Exception {

        // 1. Create CUSTOMER
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User customer = new User(
                "Pending List Customer",
                "pending.access.customer@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        customer.addRole(customerRole);
        customer = userRepository.saveAndFlush(customer);

        // 2. Generate CUSTOMER JWT
        String customerToken = jwtService.generateToken(
                customer.getId(),
                customer.getEmail(),
                Set.of("CUSTOMER")
        );

        // 3. Attempt to access admin endpoint
        mockMvc.perform(get("/api/seller/admin/applications/pending")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + customerToken
                        ))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldForbidRejectedSellerFromAccessingSellerEndpoint() throws Exception {

        // 1. Create CUSTOMER
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User customer = new User(
                "Rejected Access Customer",
                "rejected.access@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        customer.addRole(customerRole);
        customer = userRepository.saveAndFlush(customer);

        // 2. Create rejected seller application
        Seller seller = new Seller(
                customer,
                "Rejected Access Store"
        );

        seller.setStatus(SellerStatus.REJECTED);
        seller = sellerRepository.saveAndFlush(seller);

        // 3. Generate CUSTOMER JWT
        String token = jwtService.generateToken(
                customer.getId(),
                customer.getEmail(),
                Set.of("CUSTOMER")
        );

        // 4. Attempt seller-only endpoint
        mockMvc.perform(get("/api/seller/test")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        ))
                .andExpect(status().isForbidden());

        // 5. Verify rejected application remains rejected
        Seller savedSeller = sellerRepository.findById(seller.getId())
                .orElseThrow();

        assertEquals(
                SellerStatus.REJECTED,
                savedSeller.getStatus()
        );
    }

    @Test
    void shouldForbidSellerFromApprovingAnotherSeller() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow();

        // Create an approved seller who attempts the operation
        User sellerUser = new User(
                "Existing Seller",
                "existing.seller@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser.addRole(sellerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        String sellerToken = jwtService.generateToken(
                sellerUser.getId(),
                sellerUser.getEmail(),
                Set.of("CUSTOMER", "SELLER")
        );

        // Create another customer's pending application
        User applicant = new User(
                "Pending Applicant",
                "pending.applicant@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        applicant.addRole(customerRole);
        applicant = userRepository.saveAndFlush(applicant);

        Seller application = new Seller(
                applicant,
                "Pending Applicant Store"
        );

        application = sellerRepository.saveAndFlush(application);

        // Seller attempts to approve the application
        mockMvc.perform(put(
                        "/api/seller/admin/applications/"
                                + application.getId() + "/approve"
                )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + sellerToken
                        ))
                .andExpect(status().isForbidden());

        // Verify application remains pending
        Seller unchanged = sellerRepository
                .findById(application.getId())
                .orElseThrow();

        assertEquals(SellerStatus.PENDING, unchanged.getStatus());
    }

    @Test
    void shouldRejectRepeatedRejection() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User customer = new User(
                "Repeated Rejection Customer",
                "repeated.rejection@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        customer.addRole(customerRole);
        customer = userRepository.saveAndFlush(customer);

        Seller seller = new Seller(
                customer,
                "Repeated Rejection Store"
        );

        seller.setStatus(SellerStatus.REJECTED);
        seller = sellerRepository.saveAndFlush(seller);

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User admin = new User(
                "Repeated Rejection Admin",
                "repeated.rejection.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        admin.addRole(adminRole);
        admin = userRepository.saveAndFlush(admin);

        String adminToken = jwtService.generateToken(
                admin.getId(),
                admin.getEmail(),
                Set.of("ADMIN")
        );

        mockMvc.perform(put(
                        "/api/seller/admin/applications/"
                                + seller.getId() + "/reject"
                )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + adminToken
                        ))
                .andExpect(status().isConflict());

        Seller unchanged = sellerRepository
                .findById(seller.getId())
                .orElseThrow();

        assertEquals(SellerStatus.REJECTED, unchanged.getStatus());
    }

    @Test
    void shouldRejectRepeatedSuspension() throws Exception {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        User sellerUser = new User(
                "Repeated Suspension Seller",
                "repeated.suspension@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        sellerUser.addRole(customerRole);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        Seller seller = new Seller(
                sellerUser,
                "Repeated Suspension Store"
        );

        seller.setStatus(SellerStatus.SUSPENDED);
        seller = sellerRepository.saveAndFlush(seller);

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        User admin = new User(
                "Repeated Suspension Admin",
                "repeated.suspension.admin@example.com",
                "$2a$10$abcdefghijklmnopqrstuu"
        );

        admin.addRole(adminRole);
        admin = userRepository.saveAndFlush(admin);

        String adminToken = jwtService.generateToken(
                admin.getId(),
                admin.getEmail(),
                Set.of("ADMIN")
        );

        mockMvc.perform(put(
                        "/api/seller/admin/applications/"
                                + seller.getId() + "/suspend"
                )
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + adminToken
                        ))
                .andExpect(status().isConflict());

        Seller unchanged = sellerRepository
                .findById(seller.getId())
                .orElseThrow();

        assertEquals(SellerStatus.SUSPENDED, unchanged.getStatus());
    }

}