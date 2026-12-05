package com.bharathinternships.internships;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.bharathinternships.dto.InternshipRequest;
import com.bharathinternships.dto.LoginRequest;
import com.bharathinternships.dto.RegisterRequest;
import com.bharathinternships.entity.InternshipStatus;
import com.bharathinternships.entity.LocationType;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InternshipApiIntegrationTest {

    private static final String TEST_PASSWORD = "stage-three-test-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Clock deadlineClock;

    @Test
    void internshipsAreSharedAndOnlyTheirSubmitterCanUpdateOrDelete() throws Exception {
        MockHttpSession ownerSession = registerAndLogin("Owner Student");
        MockHttpSession otherSession = registerAndLogin("Other Student");
        String uniqueUrl = "https://careers.example.com/internships/" + UUID.randomUUID();

        MvcResult createResult = mockMvc.perform(post("/api/internships")
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(internshipJson("Example Corp", "Java Intern", uniqueUrl, today().plusDays(30),
                                null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.postedBy").value("Owner Student"))
                .andReturn();

        long id = objectMapper.readTree(createResult.getResponse().getContentAsByteArray()).get("id").asLong();

        MvcResult sharedList = mockMvc.perform(get("/api/internships").session(otherSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode sharedInternships = objectMapper.readTree(sharedList.getResponse().getContentAsByteArray());
        assertThat(sharedInternships.findValuesAsText("applicationUrl")).contains(uniqueUrl);

        mockMvc.perform(get("/api/internships/{id}", id).session(otherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("Example Corp"));

        mockMvc.perform(get("/api/internships/my-submissions").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));
        mockMvc.perform(get("/api/internships/my-submissions").session(otherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        InternshipRequest changedByOther = request("Example Corp", "Changed by another user", uniqueUrl,
                today().plusDays(30), null);
        mockMvc.perform(put("/api/internships/{id}", id)
                        .session(otherSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(changedByOther)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/internships/{id}", id).session(otherSession).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/internships/{id}", id).session(otherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.internshipTitle").value("Java Intern"));

        InternshipRequest ownerUpdate = request(
                "Example Corp",
                "Senior Java Intern",
                uniqueUrl,
                today().plusDays(30),
                InternshipStatus.CLOSED);
        mockMvc.perform(put("/api/internships/{id}", id)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ownerUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.internshipTitle").value("Senior Java Intern"))
                .andExpect(jsonPath("$.status").value("CLOSED"));

        mockMvc.perform(delete("/api/internships/{id}", id).session(ownerSession).with(csrf()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/internships/{id}", id).session(ownerSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void applicationUrlsAreValidatedAndDuplicateLinksAreRejected() throws Exception {
        MockHttpSession firstSession = registerAndLogin("First Student");
        MockHttpSession secondSession = registerAndLogin("Second Student");
        String urlWithoutFragment = "https://careers.example.com/roles/" + UUID.randomUUID();
        String urlWithFragment = urlWithoutFragment + "#apply";

        mockMvc.perform(post("/api/internships")
                        .session(firstSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(internshipJson("Example Corp", "Analyst Intern", urlWithFragment,
                                today().plusDays(10), null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.applicationUrl").value(urlWithoutFragment));

        mockMvc.perform(post("/api/internships")
                        .session(secondSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(internshipJson("Example Corp", "Another Role", urlWithoutFragment,
                                today().plusDays(10), null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An internship with this application URL already exists."));

        mockMvc.perform(post("/api/internships")
                        .session(firstSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(internshipJson("Example Corp", "Invalid Link", "javascript:alert(1)",
                                today().plusDays(10), null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Application URL must be a valid HTTP or HTTPS link."));
    }

    @Test
    void expiredInternshipsAreMarkedExpiredAndAnonymousUsersCannotAccessTheApi() throws Exception {
        MockHttpSession session = registerAndLogin("Deadline Student");
        assertThat(deadlineClock.getZone()).isEqualTo(ZoneId.of("Asia/Kolkata"));
        LocalDate today = today();
        String expiredUrl = "https://careers.example.com/expired/" + UUID.randomUUID();
        String todayUrl = "https://careers.example.com/today/" + UUID.randomUUID();
        String futureUrl = "https://careers.example.com/future/" + UUID.randomUUID();

        MvcResult result = mockMvc.perform(post("/api/internships")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(internshipJson("Example Corp", "Expired Intern", expiredUrl,
                                today.minusDays(1), null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.daysRemaining").value(-1))
                .andReturn();

        long id = objectMapper.readTree(result.getResponse().getContentAsByteArray()).get("id").asLong();
        MvcResult todayResult = mockMvc.perform(post("/api/internships")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(internshipJson("Example Corp", "Deadline Today", todayUrl, today, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.daysRemaining").value(0))
                .andReturn();
        long todayId = objectMapper.readTree(todayResult.getResponse().getContentAsByteArray()).get("id").asLong();
        MvcResult futureResult = mockMvc.perform(post("/api/internships")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(internshipJson("Example Corp", "Future Deadline", futureUrl,
                                today.plusDays(4), null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.daysRemaining").value(4))
                .andReturn();
        long futureId = objectMapper.readTree(futureResult.getResponse().getContentAsByteArray()).get("id").asLong();

        mockMvc.perform(get("/api/internships/{id}", id).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.daysRemaining").value(-1));

        mockMvc.perform(get("/api/internships"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/internships/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.daysRemaining").value(-1));
        mockMvc.perform(get("/api/internships/{id}", todayId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.daysRemaining").value(0));
        mockMvc.perform(get("/api/internships/{id}", futureId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.daysRemaining").value(4));
        mockMvc.perform(get("/api/internships/my-submissions"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/internships").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(internshipJson("Example Corp", "Anonymous Intern",
                                "https://careers.example.com/anonymous/" + UUID.randomUUID(),
                                today().plusDays(10), null)))
                .andExpect(status().isUnauthorized());
    }

    private MockHttpSession registerAndLogin(String fullName) throws Exception {
        String email = "internship-test-" + UUID.randomUUID() + "@example.com";
        RegisterRequest registerRequest = new RegisterRequest(fullName, email, TEST_PASSWORD, TEST_PASSWORD);
        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated());

        LoginRequest loginRequest = new LoginRequest(email, TEST_PASSWORD);
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) loginResult.getRequest().getSession(false);
    }

    private String internshipJson(
            String company,
            String title,
            String applicationUrl,
            LocalDate deadline,
            InternshipStatus status) throws Exception {
        return objectMapper.writeValueAsString(
                request(company, title, applicationUrl, deadline, status));
    }

    private LocalDate today() {
        return LocalDate.now(deadlineClock);
    }

    private InternshipRequest request(
            String company,
            String title,
            String applicationUrl,
            LocalDate deadline,
            InternshipStatus status) {
        return new InternshipRequest(
                company,
                title,
                "Software Development",
                LocationType.REMOTE,
                "Remote",
                "Paid",
                "12 weeks",
                "Current university students",
                "Java, Spring Boot, PostgreSQL",
                applicationUrl,
                deadline,
                "Build and test Java services with the engineering team.",
                status);
    }
}
