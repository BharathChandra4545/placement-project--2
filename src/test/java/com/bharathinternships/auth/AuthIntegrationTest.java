package com.bharathinternships.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.bharathinternships.entity.User;
import com.bharathinternships.repository.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("render")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void publicHomepageAndInternshipPagesAreAvailableButDashboardRequiresLogin() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"));
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Find Your Dream")));
        mockMvc.perform(get("/internships.html"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/internship.html"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/dashboard.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("/login.html")));
    }

    @Test
    void publicLoginPageIssuesCsrfCookieAndUnsafeRequestsRequireToken() throws Exception {
        MvcResult pageResult = mockMvc.perform(get("/login.html"))
                .andExpect(status().isOk())
                .andReturn();

        Cookie csrfCookie = pageResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(csrfCookie).isNotNull();
        assertThat(csrfCookie.isHttpOnly()).isFalse();
        assertThat(csrfCookie.getSecure()).isTrue();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "student@example.com",
                                  "password": "secure-password-25"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void registrationLoginCurrentUserAndLogoutUseAHashedPasswordAndSession() throws Exception {
        String email = "Stage2-" + UUID.randomUUID() + "@example.com";
        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        String registration = """
                {
                  "fullName": "Test Student",
                  "email": "%s",
                  "password": "secure-password-25",
                  "confirmPassword": "secure-password-25"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(normalizedEmail))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());

        User storedUser = userRepository.findByEmailIgnoreCase(normalizedEmail).orElseThrow();
        assertThat(storedUser.getPasswordHash()).isNotEqualTo("secure-password-25");
        assertThat(passwordEncoder.matches("secure-password-25", storedUser.getPasswordHash())).isTrue();

        String duplicateRegistration = registration.replace(email, normalizedEmail);
        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateRegistration))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An account with this email address already exists."));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        String login = """
                {
                  "email": "%s",
                  "password": "secure-password-25"
                }
                """.formatted(email.toUpperCase(Locale.ROOT));
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Test Student"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(normalizedEmail));

        mockMvc.perform(post("/api/auth/logout").with(csrf()).session(session))
                .andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registrationRejectsMismatchedPasswords() throws Exception {
        String email = "mismatch-" + UUID.randomUUID() + "@example.com";
        String registration = """
                {
                  "fullName": "Test Student",
                  "email": "%s",
                  "password": "secure-password-25",
                  "confirmPassword": "different-password"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Password and confirmation do not match."));
        assertThat(userRepository.findByEmailIgnoreCase(email)).isEmpty();
    }

    @Test
    void loginRejectsInvalidCredentialsWithoutRevealingWhichFieldWasWrong() throws Exception {
        String email = "missing-" + UUID.randomUUID() + "@example.com";
        String login = """
                {
                  "email": "%s",
                  "password": "wrong-password"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }
}
