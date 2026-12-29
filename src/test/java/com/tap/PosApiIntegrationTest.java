package com.tap;

import com.tap.configuration.JwtProvider;
import com.tap.domain.StoreStatus;
import com.tap.domain.UserRole;
import com.tap.modal.*;
import com.tap.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class PosApiIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private StoreRepository storeRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private InventoryRepository inventoryRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtProvider jwtProvider;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    private String issueJwtFor(User user) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                user.getEmail(),
                null,
                Collections.singletonList(new SimpleGrantedAuthority(user.getRole().name()))
        );
        return jwtProvider.generateToken(auth);
    }

    private User createUser(String email, UserRole role, Store store, Branch branch) {
        User u = new User();
        u.setFullName(email.split("@")[0]);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode("Demo@1234"));
        u.setRole(role);
        u.setEnabled(true);
        u.setStore(store);
        u.setBranch(branch);
        return userRepository.save(u);
    }

    @Test
    void healthAndOpenApiDocsArePublicWhileProtectedRoutesRequireAuthentication() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.swaggerUi").value("/swagger-ui.html"));

        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").isNotEmpty())
                .andExpect(jsonPath("$.components.securitySchemes.BearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/orders']").exists());

        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/orders/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void signupBlocksPrivilegeEscalationAndRbacProtectsSuperAdminRoutes() throws Exception {
        String email = "attacker-" + UUID.randomUUID() + "@demo.com";
        String signupJson = """
                {
                  "fullName": "Attacker",
                  "email": "%s",
                  "password": "Password@123",
                  "role": "ROLE_ADMIN"
                }
                """.formatted(email);

        MvcResult res = mockMvc.perform(post("/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ROLE_STORE_ADMIN"))
                .andExpect(jsonPath("$.jwt").isNotEmpty())
                .andReturn();

        User created = userRepository.findByEmail(email);
        assertThat(created.getRole()).isEqualTo(UserRole.ROLE_STORE_ADMIN);
        String storeAdminJwt = issueJwtFor(created);

        // Seeded subscription plans are accessible to authenticated users
        mockMvc.perform(get("/api/subscription-plans")
                        .header("Authorization", "Bearer " + storeAdminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))));

        // Store Admin must be forbidden from Super Admin endpoint
        mockMvc.perform(get("/api/super-admin/subscription-plans")
                        .header("Authorization", "Bearer " + storeAdminJwt))
                .andExpect(status().isForbidden());

        // Platform Admin can access Super Admin endpoint
        User platformAdmin = createUser("sa-" + UUID.randomUUID() + "@demo.com", UserRole.ROLE_ADMIN, null, null);
        String adminJwt = issueJwtFor(platformAdmin);

        mockMvc.perform(get("/api/super-admin/subscription-plans")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").isNotEmpty());
    }

    @Test
    void disabledUserJwtIsImmediatelyRejected() throws Exception {
        User user = createUser("disabled-" + UUID.randomUUID() + "@demo.com", UserRole.ROLE_STORE_ADMIN, null, null);
        String jwt = issueJwtFor(user);

        mockMvc.perform(get("/api/subscription-plans")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk());

        user.setEnabled(false);
        userRepository.saveAndFlush(user);

        mockMvc.perform(get("/api/subscription-plans")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidOrderPayloadReturnsStructured400FromGlobalExceptionHandler() throws Exception {
        User cashier = createUser("val-" + UUID.randomUUID() + "@demo.com", UserRole.ROLE_BRANCH_CASHIER, null, null);
        String jwt = issueJwtFor(cashier);

        String invalidOrderJson = """
                {
                  "paymentType": "CASH",
                  "items": []
                }
                """;

        mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidOrderJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.items").isNotEmpty());
    }

    @Test
    void endToEndCheckoutInventoryLoyaltyRefundAndCrossStoreIsolation() throws Exception {
        // Store A setup
        User ownerA = createUser("ownera-" + UUID.randomUUID() + "@demo.com", UserRole.ROLE_STORE_ADMIN, null, null);
        Store storeA = new Store();
        storeA.setBrand("Store A");
        storeA.setStoreAdmin(ownerA);
        storeA.setStatus(StoreStatus.ACTIVE);
        storeA.setTaxRate(18.0);
        storeA = storeRepository.save(storeA);
        ownerA.setStore(storeA);
        userRepository.save(ownerA);

        Branch branchA = branchRepository.save(Branch.builder().name("Branch A1").store(storeA).build());
        User cashierA = createUser("cashiera-" + UUID.randomUUID() + "@demo.com", UserRole.ROLE_BRANCH_CASHIER, storeA, branchA);

        Category categoryA = categoryRepository.save(Category.builder()
                .name("Beverages")
                .store(storeA)
                .build());

        Product productA = productRepository.save(Product.builder()
                .name("Single Malt")
                .sku("SM-" + UUID.randomUUID().toString().substring(0, 6))
                .sellingPrice(250.0)
                .category(categoryA)
                .store(storeA)
                .build());

        Inventory invA = inventoryRepository.save(Inventory.builder()
                .branch(branchA)
                .product(productA)
                .quantity(10)
                .build());

        Customer customerA = customerRepository.save(Customer.builder()
                .fullName("Alice Customer")
                .email("alice@demo.com")
                .phone("9999911111")
                .store(storeA)
                .loyaltyPoints(0)
                .build());

        // Store B setup (cross-tenant attacker)
        User ownerB = createUser("ownerb-" + UUID.randomUUID() + "@demo.com", UserRole.ROLE_STORE_ADMIN, null, null);
        Store storeB = new Store();
        storeB.setBrand("Store B");
        storeB.setStoreAdmin(ownerB);
        storeB.setStatus(StoreStatus.ACTIVE);
        storeB = storeRepository.save(storeB);
        ownerB.setStore(storeB);
        userRepository.save(ownerB);

        String cashierJwt = issueJwtFor(cashierA);
        String ownerBJwt = issueJwtFor(ownerB);

        // 1. Checkout with tampered totalAmount=1.00 -> server computes 500 + 90 tax = 590.0
        String orderPayload = """
                {
                  "customerId": %d,
                  "paymentType": "CASH",
                  "totalAmount": 1.0,
                  "items": [
                    { "productId": %d, "quantity": 2 }
                  ]
                }
                """.formatted(customerA.getId(), productA.getId());

        MvcResult orderRes = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + cashierJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(500.0))
                .andExpect(jsonPath("$.taxAmount").value(90.0))
                .andExpect(jsonPath("$.totalAmount").value(590.0))
                .andReturn();

        // Extract orderId cleanly from response JSON
        String body = orderRes.getResponse().getContentAsString();
        String idFragment = body.split("\"id\":")[1].split(",")[0].trim();
        long orderId = Long.parseLong(idFragment);

        assertThat(inventoryRepository.findById(invA.getId()).orElseThrow().getQuantity()).isEqualTo(8);
        assertThat(customerRepository.findById(customerA.getId()).orElseThrow().getLoyaltyPoints()).isEqualTo(5);

        // 2. Store B cannot access Store A's order -> 403 Forbidden
        mockMvc.perform(get("/api/orders/" + orderId)
                        .header("Authorization", "Bearer " + ownerBJwt))
                .andExpect(status().isForbidden());

        // 3. Full refund restores stock to 10 & marks order REFUNDED
        String refundPayload = """
                {
                  "orderId": %d,
                  "reason": "Customer returned sealed bottle",
                  "amount": 590.0
                }
                """.formatted(orderId);

        mockMvc.perform(post("/api/refunds")
                        .header("Authorization", "Bearer " + cashierJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refundPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(590.0));

        assertThat(inventoryRepository.findById(invA.getId()).orElseThrow().getQuantity()).isEqualTo(10);

        // 4. Duplicate refund is blocked with 409 Conflict
        mockMvc.perform(post("/api/refunds")
                        .header("Authorization", "Bearer " + cashierJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refundPayload))
                .andExpect(status().isConflict());
    }
}
