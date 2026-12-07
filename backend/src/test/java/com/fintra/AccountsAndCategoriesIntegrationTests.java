package com.fintra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fintra.dto.account.AccountRequest;
import com.fintra.dto.account.AccountResponse;
import com.fintra.dto.account.AccountUpdateRequest;
import com.fintra.dto.auth.AuthResponse;
import com.fintra.dto.category.CategoryRequest;
import com.fintra.dto.category.CategoryResponse;
import com.fintra.entity.AccountType;
import com.fintra.entity.CategoryType;
import com.fintra.repository.AccountRepository;
import com.fintra.repository.BudgetRepository;
import com.fintra.repository.CategoryRepository;
import com.fintra.repository.TransactionRepository;
import com.fintra.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class AccountsAndCategoriesIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BudgetRepository budgetRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        budgetRepository.deleteAll();
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void accountCrudFlowWithBigDecimalAndArchiveFiltering() throws Exception {
        String token = registerAndGetToken("Asha Patel", "asha.accounts@example.com");

        AccountRequest createFirst = new AccountRequest(
                "Primary Checking",
                AccountType.BANK,
                new BigDecimal("1250.75"),
                "usd"
        );
        MvcResult firstResult = mockMvc.perform(post("/api/accounts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createFirst)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Primary Checking"))
                .andExpect(jsonPath("$.type").value("BANK"))
                .andExpect(jsonPath("$.balance").value(1250.75))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.archived").value(false))
                .andReturn();

        AccountResponse createdFirst = objectMapper.readValue(
                firstResult.getResponse().getContentAsString(),
                AccountResponse.class
        );
        assertThat(createdFirst.balance()).isEqualByComparingTo("1250.75");

        AccountRequest createSecond = new AccountRequest(
                "Emergency Vault",
                AccountType.SAVINGS,
                new BigDecimal("5000.00"),
                "EUR"
        );
        MvcResult secondResult = mockMvc.perform(post("/api/accounts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createSecond)))
                .andExpect(status().isCreated())
                .andReturn();
        AccountResponse createdSecond = objectMapper.readValue(
                secondResult.getResponse().getContentAsString(),
                AccountResponse.class
        );

        // Fetch single account
        mockMvc.perform(get("/api/accounts/{id}", createdFirst.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(createdFirst.id()))
                .andExpect(jsonPath("$.name").value("Primary Checking"));

        // Duplicate account name returns 409 Conflict
        mockMvc.perform(post("/api/accounts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AccountRequest(
                                "primary checking",
                                AccountType.CASH,
                                new BigDecimal("10.00"),
                                "USD"
                        ))))
                .andExpect(status().isConflict());

        // Update account
        AccountUpdateRequest updateRequest = new AccountUpdateRequest(
                "Main Checking",
                AccountType.CARD,
                "gbp",
                false
        );
        mockMvc.perform(put("/api/accounts/{id}", createdFirst.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Main Checking"))
                .andExpect(jsonPath("$.type").value("CARD"))
                .andExpect(jsonPath("$.currency").value("GBP"))
                .andExpect(jsonPath("$.archived").value(false));

        // Archive second account via DELETE
        mockMvc.perform(delete("/api/accounts/{id}", createdSecond.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(createdSecond.id()))
                .andExpect(jsonPath("$.archived").value(true));

        // Default list excludes archived
        MvcResult activeListResult = mockMvc.perform(get("/api/accounts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        List<AccountResponse> activeAccounts = objectMapper.readValue(
                activeListResult.getResponse().getContentAsString(),
                new TypeReference<List<AccountResponse>>() {}
        );
        assertThat(activeAccounts).hasSize(1);
        assertThat(activeAccounts.get(0).id()).isEqualTo(createdFirst.id());

        // includeArchived=true returns both active and archived
        MvcResult allListResult = mockMvc.perform(get("/api/accounts")
                        .param("includeArchived", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        List<AccountResponse> allAccounts = objectMapper.readValue(
                allListResult.getResponse().getContentAsString(),
                new TypeReference<List<AccountResponse>>() {}
        );
        assertThat(allAccounts).hasSize(2);
        assertThat(allAccounts).extracting(AccountResponse::archived).containsExactly(false, true);
    }

    @Test
    void categoryCrudStarterCategoriesFilteringAndDuplicateConflict() throws Exception {
        String token = registerAndGetToken("Maya Rao", "maya.categories@example.com");

        // Starter categories seeded on registration (9 total)
        MvcResult allResult = mockMvc.perform(get("/api/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        List<CategoryResponse> starterCategories = objectMapper.readValue(
                allResult.getResponse().getContentAsString(),
                new TypeReference<List<CategoryResponse>>() {}
        );
        assertThat(starterCategories).hasSize(9);

        // Filter by type=INCOME and type=EXPENSE
        MvcResult incomeResult = mockMvc.perform(get("/api/categories")
                        .param("type", "INCOME")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        List<CategoryResponse> incomeCategories = objectMapper.readValue(
                incomeResult.getResponse().getContentAsString(),
                new TypeReference<List<CategoryResponse>>() {}
        );
        assertThat(incomeCategories).isNotEmpty();
        assertThat(incomeCategories).allMatch(c -> c.type() == CategoryType.INCOME);

        MvcResult expenseResult = mockMvc.perform(get("/api/categories")
                        .param("type", "EXPENSE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        List<CategoryResponse> expenseCategories = objectMapper.readValue(
                expenseResult.getResponse().getContentAsString(),
                new TypeReference<List<CategoryResponse>>() {}
        );
        assertThat(expenseCategories).isNotEmpty();
        assertThat(expenseCategories).allMatch(c -> c.type() == CategoryType.EXPENSE);

        // Create custom category
        CategoryRequest createRequest = new CategoryRequest("Pet Care", CategoryType.EXPENSE);
        MvcResult createdResult = mockMvc.perform(post("/api/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Pet Care"))
                .andExpect(jsonPath("$.type").value("EXPENSE"))
                .andReturn();
        CategoryResponse createdCategory = objectMapper.readValue(
                createdResult.getResponse().getContentAsString(),
                CategoryResponse.class
        );

        // Duplicate category (case-insensitive, same type) returns 409 Conflict
        mockMvc.perform(post("/api/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("pet care", CategoryType.EXPENSE))))
                .andExpect(status().isConflict());

        // Same name with different type is allowed
        mockMvc.perform(post("/api/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("Pet Care", CategoryType.INCOME))))
                .andExpect(status().isCreated());

        // Update custom category
        mockMvc.perform(put("/api/categories/{id}", createdCategory.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryRequest("Veterinary", CategoryType.EXPENSE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(createdCategory.id()))
                .andExpect(jsonPath("$.name").value("Veterinary"))
                .andExpect(jsonPath("$.type").value("EXPENSE"));

        // Delete custom category returns 204 No Content
        mockMvc.perform(delete("/api/categories/{id}", createdCategory.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        // Confirm deleted
        MvcResult afterDeleteResult = mockMvc.perform(get("/api/categories")
                        .param("type", "EXPENSE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        List<CategoryResponse> afterDelete = objectMapper.readValue(
                afterDeleteResult.getResponse().getContentAsString(),
                new TypeReference<List<CategoryResponse>>() {}
        );
        assertThat(afterDelete).noneMatch(c -> c.id().equals(createdCategory.id()));
    }

    @Test
    void ownershipIsolationPreventsIdorAcrossUsers() throws Exception {
        String userAToken = registerAndGetToken("User A", "usera@example.com");
        String userBToken = registerAndGetToken("User B", "userb@example.com");

        // User A creates an account and a category
        MvcResult accountResult = mockMvc.perform(post("/api/accounts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AccountRequest(
                                "User A Secret Bank",
                                AccountType.BANK,
                                new BigDecimal("999.99"),
                                "USD"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        AccountResponse userAAccount = objectMapper.readValue(
                accountResult.getResponse().getContentAsString(),
                AccountResponse.class
        );

        MvcResult categoryResult = mockMvc.perform(post("/api/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CategoryRequest(
                                "User A Custom Category",
                                CategoryType.EXPENSE
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        CategoryResponse userACategory = objectMapper.readValue(
                categoryResult.getResponse().getContentAsString(),
                CategoryResponse.class
        );

        // User B cannot GET, PUT, or DELETE User A's account -> 404
        mockMvc.perform(get("/api/accounts/{id}", userAAccount.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/accounts/{id}", userAAccount.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AccountUpdateRequest(
                                "Hijacked",
                                AccountType.CASH,
                                "USD",
                                false
                        ))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/accounts/{id}", userAAccount.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        // User B cannot PUT or DELETE User A's category -> 404
        mockMvc.perform(put("/api/categories/{id}", userACategory.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CategoryRequest(
                                "Hijacked Category",
                                CategoryType.EXPENSE
                        ))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/categories/{id}", userACategory.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        // User A's account and category remain untouched
        mockMvc.perform(get("/api/accounts/{id}", userAAccount.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("User A Secret Bank"))
                .andExpect(jsonPath("$.archived").value(false));
    }

    private String registerAndGetToken(String fullName, String email) throws Exception {
        String payload = """
                {
                  "fullName": "%s",
                  "email": "%s",
                  "password": "StrongPassword123"
                }
                """.formatted(fullName, email);

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();

        AuthResponse authResponse = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                AuthResponse.class
        );
        return authResponse.accessToken();
    }
}
