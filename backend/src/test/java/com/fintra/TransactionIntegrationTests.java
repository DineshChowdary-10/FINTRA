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
import com.fintra.dto.auth.AuthResponse;
import com.fintra.dto.category.CategoryResponse;
import com.fintra.dto.transaction.TransactionRequest;
import com.fintra.dto.transaction.TransactionResponse;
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
class TransactionIntegrationTests {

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
    void incomeExpenseTransferUpdateAndDeleteMaintainExactBalances() throws Exception {
        String token = registerAndGetToken("Asha Patel", "asha.tx@example.com");
        AccountResponse checking = createAccount(token, "Checking", AccountType.BANK, "1000.00", "USD");
        AccountResponse savings = createAccount(token, "Savings", AccountType.SAVINGS, "250.00", "USD");

        List<CategoryResponse> categories = listCategories(token);
        Long salaryCatId = findCategoryId(categories, "Salary", CategoryType.INCOME);
        Long foodCatId = findCategoryId(categories, "Food & Dining", CategoryType.EXPENSE);

        TransactionResponse incomeTx = createTransaction(token, new TransactionRequest(
                checking.id(), null, salaryCatId, TransactionType.INCOME,
                new BigDecimal("500.25"), "Bonus payout", LocalDate.of(2026, 12, 1)
        ));
        assertAccountBalance(token, checking.id(), "1500.25");

        TransactionResponse expenseTx = createTransaction(token, new TransactionRequest(
                checking.id(), null, foodCatId, TransactionType.EXPENSE,
                new BigDecimal("120.50"), "Groceries", LocalDate.of(2026, 12, 2)
        ));
        assertAccountBalance(token, checking.id(), "1379.75");

        TransactionResponse transferTx = createTransaction(token, new TransactionRequest(
                checking.id(), savings.id(), null, TransactionType.TRANSFER,
                new BigDecimal("300.00"), "Monthly save", LocalDate.of(2026, 12, 3)
        ));
        assertAccountBalance(token, checking.id(), "1079.75");
        assertAccountBalance(token, savings.id(), "550.00");

        mockMvc.perform(delete("/api/categories/{id}", foodCatId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isConflict());

        TransactionRequest updateReq = new TransactionRequest(
                checking.id(), null, foodCatId, TransactionType.EXPENSE,
                new BigDecimal("70.50"), "Updated groceries", LocalDate.of(2026, 12, 2)
        );
        mockMvc.perform(put("/api/transactions/{id}", expenseTx.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(70.50))
                .andExpect(jsonPath("$.description").value("Updated groceries"));
        assertAccountBalance(token, checking.id(), "1129.75");

        mockMvc.perform(get("/api/transactions")
                        .param("type", "TRANSFER")
                        .param("accountId", savings.id().toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(transferTx.id()));

        mockMvc.perform(delete("/api/transactions/{id}", transferTx.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/transactions/{id}", incomeTx.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        assertAccountBalance(token, checking.id(), "929.50");
        assertAccountBalance(token, savings.id(), "250.00");
    }

    @Test
    void validationRulesRejectInvalidTransfersAndMismatchedCategories() throws Exception {
        String token = registerAndGetToken("Maya Rao", "maya.tx@example.com");
        AccountResponse usdAcc = createAccount(token, "USD Wallet", AccountType.CASH, "100.00", "USD");
        AccountResponse eurAcc = createAccount(token, "EUR Wallet", AccountType.BANK, "100.00", "EUR");

        List<CategoryResponse> categories = listCategories(token);
        Long salaryCatId = findCategoryId(categories, "Salary", CategoryType.INCOME);

        mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TransactionRequest(
                                usdAcc.id(), usdAcc.id(), null, TransactionType.TRANSFER,
                                new BigDecimal("10.00"), "Self", LocalDate.of(2026, 12, 1)
                        ))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TransactionRequest(
                                usdAcc.id(), eurAcc.id(), null, TransactionType.TRANSFER,
                                new BigDecimal("10.00"), "FX", LocalDate.of(2026, 12, 1)
                        ))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TransactionRequest(
                                usdAcc.id(), null, salaryCatId, TransactionType.EXPENSE,
                                new BigDecimal("10.00"), "Mismatch", LocalDate.of(2026, 12, 1)
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ownershipIsolationBlocksCrossUserTransactionAccess() throws Exception {
        String userAToken = registerAndGetToken("User A", "tx.usera@example.com");
        String userBToken = registerAndGetToken("User B", "tx.userb@example.com");

        AccountResponse userAAccount = createAccount(userAToken, "A Bank", AccountType.BANK, "500.00", "USD");
        Long userAFoodCat = findCategoryId(listCategories(userAToken), "Food & Dining", CategoryType.EXPENSE);

        TransactionResponse userATx = createTransaction(userAToken, new TransactionRequest(
                userAAccount.id(), null, userAFoodCat, TransactionType.EXPENSE,
                new BigDecimal("25.00"), "Lunch", LocalDate.of(2026, 12, 2)
        ));

        mockMvc.perform(get("/api/transactions/{id}", userATx.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/transactions/{id}", userATx.id())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken))
                .andExpect(status().isNotFound());

        Long userBFoodCat = findCategoryId(listCategories(userBToken), "Food & Dining", CategoryType.EXPENSE);
        mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TransactionRequest(
                                userAAccount.id(), null, userBFoodCat, TransactionType.EXPENSE,
                                new BigDecimal("15.00"), "Attempt", LocalDate.of(2026, 12, 2)
                        ))))
                .andExpect(status().isNotFound());

        assertAccountBalance(userAToken, userAAccount.id(), "475.00");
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

    private TransactionResponse createTransaction(String token, TransactionRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), TransactionResponse.class);
    }

    private void assertAccountBalance(String token, Long accountId, String expected) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/accounts/{id}", accountId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        AccountResponse account = objectMapper.readValue(result.getResponse().getContentAsString(), AccountResponse.class);
        assertThat(account.balance()).isEqualByComparingTo(expected);
    }
}
