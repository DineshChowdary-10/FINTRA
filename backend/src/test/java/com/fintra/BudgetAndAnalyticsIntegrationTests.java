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
import com.fintra.dto.analytics.AnalyticsSummaryResponse;
import com.fintra.dto.auth.AuthResponse;
import com.fintra.dto.budget.BudgetRequest;
import com.fintra.dto.budget.BudgetResponse;
import com.fintra.dto.category.CategoryResponse;
import com.fintra.dto.transaction.TransactionRequest;
import com.fintra.entity.AccountType;
import com.fintra.entity.CategoryType;
import com.fintra.entity.TransactionType;
import com.fintra.repository.AccountRepository;
import com.fintra.repository.BudgetRepository;
import com.fintra.repository.CategoryRepository;
import com.fintra.repository.TransactionRepository;
import com.fintra.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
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
class BudgetAndAnalyticsIntegrationTests {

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
    void budgetProgressCalculationOverspendWarningAndAnalyticsSummary() throws Exception {
        String token = registerAndGetToken("Asha Patel", "asha.budget@example.com");
        AccountResponse checking = createAccount(token, "Checking", AccountType.BANK, "2000.00", "USD");
        AccountResponse savings = createAccount(token, "Savings", AccountType.SAVINGS, "500.00", "USD");

        List<CategoryResponse> categories = listCategories(token);
        Long salaryCatId = findCategoryId(categories, "Salary", CategoryType.INCOME);
        Long foodCatId = findCategoryId(categories, "Food & Dining", CategoryType.EXPENSE);
        Long transportCatId = findCategoryId(categories, "Transportation", CategoryType.EXPENSE);

        // Income in 2026-11 and 2026-12
        recordTransaction(token, new TransactionRequest(
                checking.id(), null, salaryCatId, TransactionType.INCOME,
                new BigDecimal("3000.00"), "Nov Salary", LocalDate.of(2026, 11, 25)
        ));
        recordTransaction(token, new TransactionRequest(
                checking.id(), null, salaryCatId, TransactionType.INCOME,
                new BigDecimal("3200.00"), "Dec Salary", LocalDate.of(2026, 12, 1)
        ));

        // Expenses in 2026-12: Food 250.00, Transport 60.00
        recordTransaction(token, new TransactionRequest(
                checking.id(), null, foodCatId, TransactionType.EXPENSE,
                new BigDecimal("150.00"), "Groceries", LocalDate.of(2026, 12, 2)
        ));
        recordTransaction(token, new TransactionRequest(
                checking.id(), null, foodCatId, TransactionType.EXPENSE,
                new BigDecimal("100.00"), "Dinner", LocalDate.of(2026, 12, 5)
        ));
        recordTransaction(token, new TransactionRequest(
                checking.id(), null, transportCatId, TransactionType.EXPENSE,
                new BigDecimal("60.00"), "Metro pass", LocalDate.of(2026, 12, 4)
        ));

        // Transfer should NOT count toward income or expense
        recordTransaction(token, new TransactionRequest(
                checking.id(), savings.id(), null, TransactionType.TRANSFER,
                new BigDecimal("400.00"), "Save", LocalDate.of(2026, 12, 6)
        ));

        // Create Food budget of 200.00 (spent 250.00 -> exceeded=true, 125.0%)
        MvcResult budgetRes = mockMvc.perform(post("/api/budgets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BudgetRequest(
                                foodCatId, "2026-12", new BigDecimal("200.00")
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.spentAmount").value(250.00))
                .andExpect(jsonPath("$.remainingAmount").value(-50.00))
                .andExpect(jsonPath("$.percentUsed").value(125.0))
                .andExpect(jsonPath("$.exceeded").value(true))
                .andReturn();
        BudgetResponse createdBudget = objectMapper.readValue(
                budgetRes.getResponse().getContentAsString(),
                BudgetResponse.class
        );

        // Duplicate budget returns 409 Conflict
        mockMvc.perform(post("/api/budgets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BudgetRequest(
                                foodCatId, "2026-12", new BigDecimal("300.00")
                        ))))
                .andExpect(status().isConflict());

        // INCOME category rejected for budget -> 400 Bad Request
        mockMvc.perform(post("/api/budgets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BudgetRequest(
                                salaryCatId, "2026-12", new BigDecimal("500.00")
                        ))))
                .andExpect(status().isBadRequest());

        // Update budget limit to 500.00 -> spent 250.00, remaining 250.00, 50.0%, exceeded=false
        mockMvc.perform(put("/api/budgets/{id}", createdBudget.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BudgetRequest(
                                foodCatId, "2026-12", new BigDecimal("500.00")
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingAmount").value(250.00))
                .andExpect(jsonPath("$.percentUsed").value(50.0))
                .andExpect(jsonPath("$.exceeded").value(false));

        // Analytics summary for 2026-12
        MvcResult summaryRes = mockMvc.perform(get("/api/analytics/summary")
                        .param("monthYear", "2026-12")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        AnalyticsSummaryResponse summary = objectMapper.readValue(
                summaryRes.getResponse().getContentAsString(),
                AnalyticsSummaryResponse.class
        );

        // Starting total 2500 + 3000 + 3200 - 310 = 8390.00
        assertThat(summary.totalBalance()).isEqualByComparingTo("8390.00");
        assertThat(summary.totalIncome()).isEqualByComparingTo("3200.00");
        assertThat(summary.totalExpense()).isEqualByComparingTo("310.00");
        assertThat(summary.netCashflow()).isEqualByComparingTo("2890.00");
        assertThat(summary.categoryBreakdown()).hasSize(2);
        assertThat(summary.categoryBreakdown().get(0).categoryName()).isEqualTo("Food & Dining");
        assertThat(summary.categoryBreakdown().get(0).amount()).isEqualByComparingTo("250.00");
        assertThat(summary.monthlyTrend()).hasSize(6);
        assertThat(summary.monthlyTrend().get(4).monthYear()).isEqualTo("2026-11");
        assertThat(summary.monthlyTrend().get(4).income()).isEqualByComparingTo("3000.00");
        assertThat(summary.monthlyTrend().get(5).monthYear()).isEqualTo("2026-12");
        assertThat(summary.monthlyTrend().get(5).expense()).isEqualByComparingTo("310.00");

        // Delete budget -> 204
        mockMvc.perform(delete("/api/budgets/{id}", createdBudget.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void budgetOwnershipIsolationAcrossUsers() throws Exception {
        String userAToken = registerAndGetToken("User A", "budget.a@example.com");
        String userBToken = registerAndGetToken("User B", "budget.b@example.com");

        Long userAFood = findCategoryId(listCategories(userAToken), "Food & Dining", CategoryType.EXPENSE);

        MvcResult res = mockMvc.perform(post("/api/budgets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BudgetRequest(
                                userAFood, "2026-12", new BigDecimal("300.00")
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        BudgetResponse userABudget = objectMapper.readValue(
                res.getResponse().getContentAsString(),
                BudgetResponse.class
        );

        // User B cannot update or delete User A's budget
        Long userBFood = findCategoryId(listCategories(userBToken), "Food & Dining", CategoryType.EXPENSE);
        mockMvc.perform(put("/api/budgets/{id}", userABudget.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BudgetRequest(
                                userBFood, "2026-12", new BigDecimal("100.00")
                        ))))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/budgets/{id}", userABudget.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken))
                .andExpect(status().isNotFound());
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

        return objectMapper.readValue(result.getResponse().getContentAsString(), AuthResponse.class).accessToken();
    }

    private AccountResponse createAccount(
            String token, String name, AccountType type, String balance, String currency
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/accounts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AccountRequest(name, type, new BigDecimal(balance), currency))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), AccountResponse.class);
    }

    private List<CategoryResponse> listCategories(String token) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(
                result.getResponse().getContentAsString(),
                new TypeReference<List<CategoryResponse>>() {}
        );
    }

    private Long findCategoryId(List<CategoryResponse> categories, String name, CategoryType type) {
        return categories.stream()
                .filter(c -> c.name().equals(name) && c.type() == type)
                .findFirst()
                .orElseThrow()
                .id();
    }

    private void recordTransaction(String token, TransactionRequest request) throws Exception {
        mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());
    }
}
