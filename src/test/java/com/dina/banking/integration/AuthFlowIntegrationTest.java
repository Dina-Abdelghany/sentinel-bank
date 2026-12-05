package com.dina.banking.integration;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthFlowIntegrationTest extends IntegrationTestSupport {

    @Test
    void registerLoginAndReadOwnProfile() throws Exception {
        String username = uniqueUsername();
        register(username, PASSWORD, LocalDate.of(1995, 3, 15))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String token = token(username);

        mvc.perform(auth(get("/api/users/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));
    }

    @Test
    void passwordsAreStoredHashedNotInPlainText() throws Exception {
        String username = uniqueUsername();
        newCustomer(username);

        String hash = userRepository.findByUsername(username).orElseThrow().getPasswordHash();
        assertThat(hash).isNotEqualTo(PASSWORD).startsWith("$2");
    }

    @Test
    void rejectsWeakPasswordWithFieldErrors() throws Exception {
        register(uniqueUsername(), "onlyletters", LocalDate.of(1995, 3, 15))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void rejectsDuplicateUsername() throws Exception {
        String username = uniqueUsername();
        newCustomer(username);

        register(username, PASSWORD, LocalDate.of(1995, 3, 15))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    }

    @Test
    void rejectsUnderageCustomers() throws Exception {
        register(uniqueUsername(), PASSWORD, LocalDate.now().minusYears(17))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNDERAGE"));
    }

    @Test
    void protectedEndpointsRequireAToken() throws Exception {
        mvc.perform(get("/api/accounts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mvc.perform(auth(get("/api/accounts"), "not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void locksUserAfterFiveFailedLogins() throws Exception {
        String username = uniqueUsername();
        newCustomer(username);

        for (int attempt = 1; attempt <= 4; attempt++) {
            login(username, "WrongPass1")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        login(username, "WrongPass1")
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("USER_LOCKED"))
                .andExpect(jsonPath("$.lockedUntil").exists());

        // Even the right password is refused while the lock lasts.
        login(username, PASSWORD).andExpect(status().isLocked());
    }

    @Test
    void unknownUserGetsTheSameErrorAsWrongPassword() throws Exception {
        login("nobody" + uniqueUsername(), PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void customersCannotUseTheAdminApi() throws Exception {
        String token = newCustomer();

        mvc.perform(auth(get("/api/admin/users"), token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void disablingAUserInvalidatesTheirExistingToken() throws Exception {
        String username = uniqueUsername();
        String customerToken = newCustomer(username);
        String adminToken = newAdmin();

        mvc.perform(auth(post("/api/admin/users/{u}/disable", username), adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mvc.perform(auth(get("/api/accounts"), customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER_DISABLED"));
    }

    @Test
    void changePasswordRequiresTheCurrentOne() throws Exception {
        String username = uniqueUsername();
        String token = newCustomer(username);

        mvc.perform(json(auth(post("/api/auth/change-password"), token),
                        """
                        {"currentPassword":"Wrong1234","newPassword":"NewPassword9"}"""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("WRONG_CURRENT_PASSWORD"));

        mvc.perform(json(auth(post("/api/auth/change-password"), token),
                        """
                        {"currentPassword":"%s","newPassword":"NewPassword9"}""".formatted(PASSWORD)))
                .andExpect(status().isNoContent());

        login(username, "NewPassword9").andExpect(status().isOk());
    }
}
