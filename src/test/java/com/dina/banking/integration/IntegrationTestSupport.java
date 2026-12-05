package com.dina.banking.integration;

import com.dina.banking.model.Role;
import com.dina.banking.model.User;
import com.dina.banking.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full application (security filters, MVC, JPA, Flyway on H2) driven through HTTP with MockMvc.
 * Tests share one Spring context and database, so every test creates its own uniquely named users.
 */
@SpringBootTest
@ActiveProfiles("test")
abstract class IntegrationTestSupport {

    protected static final String PASSWORD = "Password123";
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    private WebApplicationContext context;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    protected MockMvc mvc;

    @BeforeEach
    void setUpMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ------------------------------------------------------------ users

    protected static String uniqueUsername() {
        return "user" + SEQUENCE.incrementAndGet();
    }

    protected ResultActions register(String username, String password, LocalDate dateOfBirth) throws Exception {
        int n = SEQUENCE.incrementAndGet();
        String body = """
                {"username":"%s","fullName":"Test User","email":"%s@test.local","phoneNumber":"010%08d",
                 "dateOfBirth":"%s","password":"%s"}""".formatted(username, username, n, dateOfBirth, password);
        return mvc.perform(json(post("/api/auth/register"), body));
    }

    protected ResultActions login(String username, String password) throws Exception {
        return mvc.perform(json(post("/api/auth/login"),
                """
                {"username":"%s","password":"%s"}""".formatted(username, password)));
    }

    /** Registers a new customer and returns a bearer token for them. */
    protected String newCustomer(String username) throws Exception {
        register(username, PASSWORD, LocalDate.of(1995, 3, 15)).andExpect(status().isCreated());
        return token(username);
    }

    protected String newCustomer() throws Exception {
        return newCustomer(uniqueUsername());
    }

    /** Admins can't self-register, so they are inserted directly. */
    protected String newAdmin() throws Exception {
        String username = "admin" + SEQUENCE.incrementAndGet();
        int n = SEQUENCE.incrementAndGet();
        userRepository.save(new User(username, "Admin", username + "@test.local", "%011d".formatted(n),
                LocalDate.of(1990, 1, 1), passwordEncoder.encode(PASSWORD), Role.ADMIN, Instant.now()));
        return token(username);
    }

    protected String token(String username) throws Exception {
        String response = login(username, PASSWORD).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    // ------------------------------------------------------------ accounts and money

    protected String openAccount(String token) throws Exception {
        String response = mvc.perform(auth(post("/api/accounts"), token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accountNumber");
    }

    protected void deposit(String token, String accountNumber, String amount) throws Exception {
        mvc.perform(json(auth(post("/api/accounts/{n}/deposits", accountNumber), token),
                        """
                        {"amount":%s}""".formatted(amount)))
                .andExpect(status().isCreated());
    }

    protected ResultActions transfer(String token, String from, String to, String amount, String idempotencyKey)
            throws Exception {
        MockHttpServletRequestBuilder request = json(auth(post("/api/transfers"), token),
                """
                {"sourceAccountNumber":"%s","targetAccountNumber":"%s","amount":%s}""".formatted(from, to, amount));
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return mvc.perform(request);
    }

    protected BigDecimal balance(String token, String accountNumber) throws Exception {
        String response = mvc.perform(auth(get("/api/accounts/{n}", accountNumber), token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Object value = JsonPath.read(response, "$.balance");
        return new BigDecimal(value.toString());
    }

    // ------------------------------------------------------------ request helpers

    protected static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static String read(ResultActions result, String path) throws Exception {
        Object value = JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
        return String.valueOf(value);
    }
}
