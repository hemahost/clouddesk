package com.clouddesk.organization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.clouddesk.user.User;
import com.clouddesk.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
class OrganizationControllerIntegrationTests {

    private static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = "{noop}" + PASSWORD;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void clearDatabase() {
        membershipRepository.deleteAll();
        organizationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @AfterEach
    void cleanDatabaseAfterTest() {
        clearDatabase();
    }

    @Test
    void createsOrganizationAndOwnerMembershipInOneRequest() throws Exception {
        User owner = saveUser("Ada Lovelace", "ada@example.com");
        MockHttpSession session = login(owner.getEmail());

        mockMvc.perform(post("/api/organizations")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  Analytical Engines Ltd  "}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern(
                        "/api/organizations/\\d+")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Analytical Engines Ltd"))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        assertEquals(1, organizationRepository.count());
        OrganizationMembership membership = membershipRepository.findAll().getFirst();
        assertEquals(owner.getId(), membership.getUser().getId());
        assertEquals(MembershipRole.OWNER, membership.getRole());
        assertNotNull(membership.getJoinedAt());
    }

    @Test
    void listsOnlySignedInUsersOrganizationsInNameOrder() throws Exception {
        User firstUser = saveUser("First User", "first@example.com");
        User secondUser = saveUser("Second User", "second@example.com");
        MockHttpSession firstSession = login(firstUser.getEmail());
        MockHttpSession secondSession = login(secondUser.getEmail());

        createOrganization(firstSession, "Zeta Company");
        createOrganization(firstSession, "Alpha Company");
        createOrganization(secondSession, "Hidden Company");

        mockMvc.perform(get("/api/organizations").session(firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Alpha Company"))
                .andExpect(jsonPath("$[0].role").value("OWNER"))
                .andExpect(jsonPath("$[1].name").value("Zeta Company"));
    }

    @Test
    void requiresAuthenticationAndCsrfForCreation() throws Exception {
        mockMvc.perform(post("/api/organizations")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Unauthenticated Company"}
                                """))
                .andExpect(status().isUnauthorized());

        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession session = login(owner.getEmail());
        mockMvc.perform(post("/api/organizations")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Missing CSRF Company"}
                                """))
                .andExpect(status().isForbidden());

        assertEquals(0, organizationRepository.count());
    }

    @Test
    void rejectsBlankOrganizationName() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession session = login(owner.getEmail());

        mockMvc.perform(post("/api/organizations")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        assertEquals(0, organizationRepository.count());
    }

    @Test
    void preventsOwnerFromDeletingAccountAndOrphaningOrganization() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession session = login(owner.getEmail());
        createOrganization(session, "Owner Company");

        mockMvc.perform(delete("/api/users/{id}", owner.getId())
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "Transfer or delete owned organizations before deleting your account"));

        assertTrue(userRepository.existsById(owner.getId()));
        assertEquals(1, organizationRepository.count());
        assertEquals(1, membershipRepository.count());
    }

    private User saveUser(String name, String email) {
        return userRepository.saveAndFlush(new User(name, email, PASSWORD_HASH));
    }

    private MockHttpSession login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        return session;
    }

    private void createOrganization(MockHttpSession session, String name) throws Exception {
        mockMvc.perform(post("/api/organizations")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s"}
                                """.formatted(name)))
                .andExpect(status().isCreated());
    }
}
