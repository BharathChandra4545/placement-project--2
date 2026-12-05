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

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.zaxxer.hikari.HikariDataSource;
import com.bharathinternships.entity.User;
import com.bharathinternships.repository.UserRepository;

@SpringBootTest(properties = "CRON_SECRET=test-cron-secret")
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("vercel")
class AuthIntegrationTest {

    @DynamicPropertySource
    static void provideLocalDatabaseForVercelProfile(DynamicPropertyRegistry registry) {
        registry.add("DB_POSTGRES_URL", () -> System.getenv("DB_URL"));
        registry.add("DB_POSTGRES_USER", () -> System.getenv("DB_USERNAME"));
        registry.add("DB_POSTGRES_PASSWORD", () -> System.getenv("DB_PASSWORD"));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private HikariDataSource dataSource;

    @Autowired
    private PlatformTransactionManager transactionManager;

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
    void registrationLoginCurrentUserAndLogoutUsePersistentHashedSession() throws Exception {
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

        Cookie sessionCookie = loginResult.getResponse().getCookie("JSESSIONID");
        assertThat(sessionCookie).isNotNull();
        assertThat(sessionCookie.isHttpOnly()).isTrue();
        assertThat(sessionCookie.getSecure()).isTrue();
        String sessionId = new String(
                Base64.getUrlDecoder().decode(sessionCookie.getValue()),
                StandardCharsets.UTF_8);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM SPRING_SESSION WHERE SESSION_ID = ?",
                Integer.class,
                sessionId)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = current_schema()
                  AND table_name IN ('spring_session', 'spring_session_attributes')
                """,
                Integer.class)).isEqualTo(2);

        JdbcIndexedSessionRepository anotherInstanceRepository = new JdbcIndexedSessionRepository(
                jdbcTemplate,
                new TransactionTemplate(transactionManager));
        anotherInstanceRepository.afterPropertiesSet();
        try {
            SessionRepository<? extends Session> sessionRepository = anotherInstanceRepository;
            Session sharedSession = sessionRepository.findById(sessionId);
            assertThat(sharedSession).isNotNull();
            Object securityContext = sharedSession.getAttribute("SPRING_SECURITY_CONTEXT");
            assertThat(securityContext).isNotNull();
        } finally {
            anotherInstanceRepository.destroy();
        }

        mockMvc.perform(get("/internships.html").cookie(sessionCookie))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-auth-nav")));
        mockMvc.perform(get("/api/auth/me").cookie(sessionCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(normalizedEmail));
        mockMvc.perform(get("/").cookie(sessionCookie))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"));
        mockMvc.perform(get("/index.html").cookie(sessionCookie))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-auth-nav")));
        mockMvc.perform(get("/api/auth/me").cookie(sessionCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(normalizedEmail));

        mockMvc.perform(post("/api/auth/logout").with(csrf()).cookie(sessionCookie))
                .andExpect(status().isNoContent());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM SPRING_SESSION WHERE SESSION_ID = ?",
                Integer.class,
                sessionId)).isZero();

        mockMvc.perform(get("/api/auth/me").cookie(sessionCookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void vercelProfileUsesSmallPoolAndReturnsConnectionsAfterUse() throws SQLException {
        assertThat(dataSource.getMaximumPoolSize()).isEqualTo(2);
        assertThat(dataSource.getMinimumIdle()).isZero();

        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.isValid(2)).isTrue();
        }

        assertThat(dataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test
    void deadlineCronRequiresItsBearerSecret() throws Exception {
        mockMvc.perform(get("/api/internal/expire-deadlines"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/internal/expire-deadlines")
                        .header("Authorization", "Bearer invalid-secret"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/internal/expire-deadlines")
                        .header("Authorization", "Bearer test-cron-secret"))
                .andExpect(status().isNoContent());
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
