
package com.sarthak.documentapi;

import com.sarthak.documentapi.entity.User;
import com.sarthak.documentapi.repository.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String uniqueEmail() {
        return "test-" + UUID.randomUUID() + "@docmind.com";
    }

    private void registerUser(String email, String password) throws Exception {

        String requestBody = """
                {
                    "name": "DocMind Test User",
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(email, password);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());
    }

    @Test
    void registerNewUserSuccessfully() throws Exception {

        String email = uniqueEmail();
        String password = "StrongPass123";

        String requestBody = """
                {
                    "name": "DocMind Test User",
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(email, password);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.name").value("DocMind Test User"));

        User savedUser = userRepository.findByEmail(email).orElseThrow();

        assertNotNull(savedUser.getId());
        assertNotEquals(password, savedUser.getPassword());
        assertTrue(passwordEncoder.matches(password, savedUser.getPassword()));
    }

    @Test
    void duplicateEmailRegistrationReturnsConflict() throws Exception {

        String email = uniqueEmail();

        registerUser(email, "StrongPass123");

        String requestBody = """
                {
                    "name": "Another User",
                    "email": "%s",
                    "password": "StrongPass123"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isConflict());
    }

    @Test
    void loginWithCorrectCredentialsReturnsJwt() throws Exception {

        String email = uniqueEmail();
        String password = "StrongPass123";

        registerUser(email, password);

        String requestBody = """
                {
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(email, password);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void loginWithIncorrectPasswordReturnsUnauthorized() throws Exception {

        String email = uniqueEmail();

        registerUser(email, "StrongPass123");

        String requestBody = """
                {
                    "email": "%s",
                    "password": "WrongPassword123"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithNonexistentEmailReturnsUnauthorized() throws Exception {

        String email = uniqueEmail();

        String requestBody = """
                {
                    "email": "%s",
                    "password": "StrongPass123"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnauthorized());
    }
    @Test
    void registrationWithInvalidInputReturnsBadRequest() throws Exception {

        String requestBody = """
            {
                "name": "",
                "email": "invalid-email",
                "password": "123"
            }
            """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

}
