package com.clouddesk.team;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
class TeamControllerIntegrationTests {

    private static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = "{noop}" + PASSWORD;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TeamMembershipRepository teamMembershipRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void clearDatabase() {
        teamMembershipRepository.deleteAll();
        teamRepository.deleteAll();
        membershipRepository.deleteAll();
        organizationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @AfterEach
    void cleanDatabaseAfterTest() {
        clearDatabase();
    }

    @Test
    void ownerCreatesTeam() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");

        mockMvc.perform(post("/api/organizations/{organizationId}/teams", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  Platform Engineering  "}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern(
                        "/api/organizations/%d/teams/\\d+".formatted(organizationId))))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.organizationId").value(organizationId))
                .andExpect(jsonPath("$.name").value("Platform Engineering"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        Team team = teamRepository.findAll().getFirst();
        assertEquals("Platform Engineering", team.getName());
        assertEquals("platform engineering", team.getNameKey());
        assertEquals(organizationId, team.getOrganization().getId());
    }

    @Test
    void adminCreatesTeamsAndMemberListsThemInNameOrder() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User admin = saveUser("Admin", "admin@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, admin.getEmail(), "ADMIN");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");

        createTeam(login(admin.getEmail()), organizationId, "Zeta Team");
        createTeam(ownerSession, organizationId, "Alpha Team");

        mockMvc.perform(get("/api/organizations/{organizationId}/teams", organizationId)
                        .session(login(member.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Alpha Team"))
                .andExpect(jsonPath("$[1].name").value("Zeta Team"));
    }

    @Test
    void memberCannotCreateTeamAndOutsiderCannotListTeams() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        User outsider = saveUser("Outsider", "outsider@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");

        mockMvc.perform(post("/api/organizations/{organizationId}/teams", organizationId)
                        .session(login(member.getEmail()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Forbidden Team"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/organizations/{organizationId}/teams", organizationId)
                        .session(login(outsider.getEmail())))
                .andExpect(status().isForbidden());

        assertEquals(0, teamRepository.count());
    }

    @Test
    void rejectsCaseInsensitiveDuplicateBlankNameAndMissingCsrf() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        createTeam(ownerSession, organizationId, "Engineering");

        mockMvc.perform(post("/api/organizations/{organizationId}/teams", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"engineering"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "A team with this name already exists in the organization"));

        mockMvc.perform(post("/api/organizations/{organizationId}/teams", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        mockMvc.perform(post("/api/organizations/{organizationId}/teams", organizationId)
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"No CSRF Team"}
                                """))
                .andExpect(status().isForbidden());

        assertEquals(1, teamRepository.count());
    }

    @Test
    void deletingOrganizationCascadesToTeams() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "Disposable Company");
        createTeam(ownerSession, organizationId, "Operations");

        mockMvc.perform(delete("/api/organizations/{organizationId}", organizationId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, teamRepository.count());
        assertEquals(0, organizationRepository.count());
    }

    @Test
    void adminRenamesTeamAndDuplicateNameIsRejected() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User admin = saveUser("Admin", "admin@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, admin.getEmail(), "ADMIN");
        long teamId = createTeam(ownerSession, organizationId, "Engineering");
        createTeam(ownerSession, organizationId, "Operations");

        mockMvc.perform(patch("/api/organizations/{organizationId}/teams/{teamId}",
                        organizationId, teamId)
                        .session(login(admin.getEmail()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  Product Engineering  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Product Engineering"));

        mockMvc.perform(patch("/api/organizations/{organizationId}/teams/{teamId}",
                        organizationId, teamId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"operations"}
                                """))
                .andExpect(status().isConflict());

        assertEquals("Product Engineering", teamRepository.findById(teamId).orElseThrow().getName());
    }

    @Test
    void memberCannotManageTeamsAndManagerCanDeleteTeam() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long teamId = createTeam(ownerSession, organizationId, "Engineering");
        MockHttpSession memberSession = login(member.getEmail());

        mockMvc.perform(patch("/api/organizations/{organizationId}/teams/{teamId}",
                        organizationId, teamId)
                        .session(memberSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Forbidden Rename"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/organizations/{organizationId}/teams/{teamId}",
                        organizationId, teamId)
                        .session(memberSession)
                        .with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/organizations/{organizationId}/teams/{teamId}",
                        organizationId, teamId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, teamRepository.count());
    }

    @Test
    void managerAddsListsAndRemovesTeamMember() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User admin = saveUser("Admin", "admin@example.com");
        User member = saveUser("Ada Member", "ada@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, admin.getEmail(), "ADMIN");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long teamId = createTeam(ownerSession, organizationId, "Engineering");
        MockHttpSession adminSession = login(admin.getEmail());

        mockMvc.perform(post("/api/organizations/{organizationId}/teams/{teamId}/members",
                        organizationId, teamId)
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":%d}
                                """.formatted(member.getId())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "/api/organizations/%d/teams/%d/members/%d"
                                .formatted(organizationId, teamId, member.getId())))
                .andExpect(jsonPath("$.userId").value(member.getId()))
                .andExpect(jsonPath("$.name").value("Ada Member"))
                .andExpect(jsonPath("$.organizationRole").value("MEMBER"))
                .andExpect(jsonPath("$.joinedAt").isNotEmpty());

        mockMvc.perform(get("/api/organizations/{organizationId}/teams/{teamId}/members",
                        organizationId, teamId)
                        .session(login(member.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value(member.getEmail()));

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/teams/{teamId}/members/{memberUserId}",
                        organizationId, teamId, member.getId())
                        .session(adminSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, teamMembershipRepository.count());
    }

    @Test
    void rejectsDuplicateOutsiderAndMemberManagedTeamMemberships() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        User outsider = saveUser("Outsider", "outsider@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long teamId = createTeam(ownerSession, organizationId, "Engineering");
        addTeamMember(ownerSession, organizationId, teamId, member.getId());

        mockMvc.perform(post("/api/organizations/{organizationId}/teams/{teamId}/members",
                        organizationId, teamId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":%d}
                                """.formatted(member.getId())))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/organizations/{organizationId}/teams/{teamId}/members",
                        organizationId, teamId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":%d}
                                """.formatted(outsider.getId())))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete(
                        "/api/organizations/{organizationId}/teams/{teamId}/members/{memberUserId}",
                        organizationId, teamId, member.getId())
                        .session(login(member.getEmail()))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        assertEquals(1, teamMembershipRepository.count());
    }

    @Test
    void removingOrganizationMemberCascadesTeamMembership() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long teamId = createTeam(ownerSession, organizationId, "Engineering");
        addTeamMember(ownerSession, organizationId, teamId, member.getId());

        mockMvc.perform(delete("/api/organizations/{organizationId}/members/{memberUserId}",
                        organizationId, member.getId())
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, teamMembershipRepository.count());
        assertEquals(1, teamRepository.count());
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

        String location = result.getResponse().getHeader("Location");
        assertNotNull(location);
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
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

        String location = result.getResponse().getHeader("Location");
        assertNotNull(location);
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    private void addTeamMember(
            MockHttpSession session,
            long organizationId,
            long teamId,
            long userId) throws Exception {
        mockMvc.perform(post("/api/organizations/{organizationId}/teams/{teamId}/members",
                        organizationId, teamId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":%d}
                                """.formatted(userId)))
                .andExpect(status().isCreated());
    }
}
