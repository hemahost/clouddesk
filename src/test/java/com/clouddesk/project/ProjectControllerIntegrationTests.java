package com.clouddesk.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

import com.clouddesk.organization.OrganizationMembershipRepository;
import com.clouddesk.organization.OrganizationRepository;
import com.clouddesk.user.User;
import com.clouddesk.user.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
class ProjectControllerIntegrationTests {

    private static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = "{noop}" + PASSWORD;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void clearDatabase() {
        projectRepository.deleteAll();
        membershipRepository.deleteAll();
        organizationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @AfterEach
    void cleanDatabaseAfterTest() {
        clearDatabase();
    }

    @Test
    void ownerCreatesProjectAssignedToTeam() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long teamId = createTeam(ownerSession, organizationId, "Engineering");

        mockMvc.perform(post("/api/organizations/{organizationId}/projects", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"  Customer Portal  ",
                                  "description":"  Build the customer workspace  ",
                                  "teamId":%d
                                }
                                """.formatted(teamId)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern(
                        "/api/organizations/%d/projects/\\d+".formatted(organizationId))))
                .andExpect(jsonPath("$.organizationId").value(organizationId))
                .andExpect(jsonPath("$.teamId").value(teamId))
                .andExpect(jsonPath("$.teamName").value("Engineering"))
                .andExpect(jsonPath("$.name").value("Customer Portal"))
                .andExpect(jsonPath("$.description").value("Build the customer workspace"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());

        Project project = projectRepository.findAll().getFirst();
        assertEquals("customer portal", project.getNameKey());
        assertEquals(ProjectStatus.ACTIVE, project.getStatus());
    }

    @Test
    void memberListsAndViewsProjectsButOutsiderCannot() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        User outsider = saveUser("Outsider", "outsider@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long zetaId = createProject(ownerSession, organizationId, "Zeta Project", null);
        long alphaId = createProject(ownerSession, organizationId, "Alpha Project", null);
        MockHttpSession memberSession = login(member.getEmail());

        mockMvc.perform(get("/api/organizations/{organizationId}/projects", organizationId)
                        .session(memberSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(alphaId))
                .andExpect(jsonPath("$[1].id").value(zetaId));

        mockMvc.perform(get("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, alphaId)
                        .session(memberSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alpha Project"));

        mockMvc.perform(get("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, alphaId)
                        .session(login(outsider.getEmail())))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminUpdatesAssignmentAndProjectStatus() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User admin = saveUser("Admin", "admin@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, admin.getEmail(), "ADMIN");
        long firstTeamId = createTeam(ownerSession, organizationId, "Engineering");
        long secondTeamId = createTeam(ownerSession, organizationId, "Product");
        long projectId = createProject(ownerSession, organizationId, "Portal", firstTeamId);
        MockHttpSession adminSession = login(admin.getEmail());

        mockMvc.perform(patch("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, projectId)
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"  Customer Portal  ",
                                  "description":"  Revised scope  ",
                                  "teamId":%d
                                }
                                """.formatted(secondTeamId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Customer Portal"))
                .andExpect(jsonPath("$.description").value("Revised scope"))
                .andExpect(jsonPath("$.teamId").value(secondTeamId));

        mockMvc.perform(patch("/api/organizations/{organizationId}/projects/{projectId}/status",
                        organizationId, projectId)
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ARCHIVED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        mockMvc.perform(patch("/api/organizations/{organizationId}/projects/{projectId}/status",
                        organizationId, projectId)
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void memberCannotMutateProjects() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Portal", null);
        MockHttpSession memberSession = login(member.getEmail());

        mockMvc.perform(post("/api/organizations/{organizationId}/projects", organizationId)
                        .session(memberSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Forbidden Project"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, projectId)
                        .session(memberSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Forbidden Rename"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/organizations/{organizationId}/projects/{projectId}/status",
                        organizationId, projectId)
                        .session(memberSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ARCHIVED"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, projectId)
                        .session(memberSession)
                        .with(csrf()))
                .andExpect(status().isForbidden());

        assertEquals(1, projectRepository.count());
    }

    @Test
    void rejectsDuplicateNameCrossOrganizationTeamAndInvalidInput() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long firstOrganizationId = createOrganization(ownerSession, "First Company");
        long secondOrganizationId = createOrganization(ownerSession, "Second Company");
        long otherTeamId = createTeam(ownerSession, secondOrganizationId, "Other Team");
        createProject(ownerSession, firstOrganizationId, "Portal", null);

        mockMvc.perform(post("/api/organizations/{organizationId}/projects", firstOrganizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"portal"}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/organizations/{organizationId}/projects", firstOrganizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Cross Tenant","teamId":%d}
                                """.formatted(otherTeamId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/organizations/{organizationId}/projects", firstOrganizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        mockMvc.perform(patch("/api/organizations/{organizationId}/projects/{projectId}/status",
                        firstOrganizationId, projectRepository.findAll().getFirst().getId())
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"UNKNOWN"}
                                """))
                .andExpect(status().isBadRequest());

        assertEquals(1, projectRepository.count());
    }

    @Test
    void deletingTeamPreservesProjectAndClearsAssignment() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long teamId = createTeam(ownerSession, organizationId, "Engineering");
        long projectId = createProject(ownerSession, organizationId, "Portal", teamId);

        mockMvc.perform(delete("/api/organizations/{organizationId}/teams/{teamId}",
                        organizationId, teamId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, projectId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamId").doesNotExist())
                .andExpect(jsonPath("$.teamName").doesNotExist());

        Project project = projectRepository.findById(projectId).orElseThrow();
        assertNull(project.getTeam());
    }

    @Test
    void managerDeletesProjectAndOrganizationDeletionCascadesProjects() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long firstProjectId = createProject(ownerSession, organizationId, "First", null);
        createProject(ownerSession, organizationId, "Second", null);

        mockMvc.perform(delete("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, firstProjectId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());
        assertEquals(1, projectRepository.count());

        mockMvc.perform(delete("/api/organizations/{organizationId}", organizationId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, projectRepository.count());
        assertEquals(0, organizationRepository.count());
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

    private long createOrganization(MockHttpSession session, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations")
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s"}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn();
        return idFromLocation(result);
    }

    private void addMember(
            MockHttpSession ownerSession,
            long organizationId,
            String email,
            String role) throws Exception {
        mockMvc.perform(post("/api/organizations/{organizationId}/members", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","role":"%s"}
                                """.formatted(email, role)))
                .andExpect(status().isCreated());
    }

    private long createTeam(MockHttpSession session, long organizationId, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations/{organizationId}/teams", organizationId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s"}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn();
        return idFromLocation(result);
    }

    private long createProject(
            MockHttpSession session,
            long organizationId,
            String name,
            Long teamId) throws Exception {
        String body = teamId == null
                ? """
                        {"name":"%s"}
                        """.formatted(name)
                : """
                        {"name":"%s","teamId":%d}
                        """.formatted(name, teamId);
        MvcResult result = mockMvc.perform(post("/api/organizations/{organizationId}/projects", organizationId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return idFromLocation(result);
    }

    private long idFromLocation(MvcResult result) {
        String location = result.getResponse().getHeader("Location");
        assertNotNull(location);
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }
}
