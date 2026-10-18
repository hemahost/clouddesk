package com.clouddesk.organization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import com.jayway.jsonpath.JsonPath;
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
class OrganizationInvitationControllerIntegrationTests {

    private static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = "{noop}" + PASSWORD;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrganizationInvitationRepository invitationRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InvitationTokenService tokenService;

    @BeforeEach
    void clearDatabase() {
        invitationRepository.deleteAll();
        membershipRepository.deleteAll();
        organizationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @AfterEach
    void cleanDatabaseAfterTest() {
        clearDatabase();
    }

    @Test
    void ownerCreatesAndListsHashedInvitation() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");

        TestInvitation created = createInvitation(
                ownerSession, organizationId, "NEW.USER@EXAMPLE.COM", "ADMIN");

        OrganizationInvitation stored = invitationRepository.findById(created.id()).orElseThrow();
        assertEquals("new.user@example.com", stored.getEmail());
        assertNotEquals(created.token(), stored.getTokenHash());
        assertEquals(tokenService.hash(created.token()), stored.getTokenHash());

        mockMvc.perform(get("/api/organizations/{organizationId}/invitations", organizationId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(created.id()))
                .andExpect(jsonPath("$[0].email").value("new.user@example.com"))
                .andExpect(jsonPath("$[0].role").value("ADMIN"))
                .andExpect(jsonPath("$[0].invitedByUserId").value(owner.getId()))
                .andExpect(jsonPath("$[0].token").doesNotExist());
    }

    @Test
    void userRegistersAfterInvitationAndAcceptsItOnce() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        TestInvitation invitation = createInvitation(
                ownerSession, organizationId, "new.member@example.com", "MEMBER");

        User newMember = saveUser("New Member", "new.member@example.com");
        MockHttpSession memberSession = login(newMember.getEmail());
        acceptInvitation(memberSession, invitation.token())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(organizationId))
                .andExpect(jsonPath("$.role").value("MEMBER"));

        assertTrue(membershipRepository
                .existsByOrganization_IdAndUser_Id(organizationId, newMember.getId()));
        assertEquals(0, invitationRepository.count());

        acceptInvitation(memberSession, invitation.token())
                .andExpect(status().isNotFound());
    }

    @Test
    void ownerRevokesInvitation() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User invitedUser = saveUser("Invited User", "invited@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        TestInvitation invitation = createInvitation(
                ownerSession, organizationId, invitedUser.getEmail(), "MEMBER");

        mockMvc.perform(delete("/api/organizations/{organizationId}/invitations/{invitationId}",
                        organizationId, invitation.id())
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, invitationRepository.count());
        acceptInvitation(login(invitedUser.getEmail()), invitation.token())
                .andExpect(status().isNotFound());
    }

    @Test
    void enforcesInvitationCreationRules() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail());
        MockHttpSession memberSession = login(member.getEmail());

        performCreateInvitation(memberSession, organizationId, "first@example.com", "MEMBER")
                .andExpect(status().isForbidden());

        performCreateInvitation(ownerSession, organizationId, "owner-role@example.com", "OWNER")
                .andExpect(status().isBadRequest());

        performCreateInvitation(ownerSession, organizationId, member.getEmail(), "MEMBER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "This user is already a member of the organization"));

        createInvitation(ownerSession, organizationId, "pending@example.com", "MEMBER");
        performCreateInvitation(ownerSession, organizationId, "PENDING@EXAMPLE.COM", "ADMIN")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "A pending invitation already exists for this email"));
    }

    @Test
    void rejectsWrongAccountAndExpiredInvitation() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User invitedUser = saveUser("Invited", "invited@example.com");
        User wrongUser = saveUser("Wrong User", "wrong@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        TestInvitation invitation = createInvitation(
                ownerSession, organizationId, invitedUser.getEmail(), "MEMBER");

        acceptInvitation(login(wrongUser.getEmail()), invitation.token())
                .andExpect(status().isForbidden());
        assertTrue(invitationRepository.existsById(invitation.id()));

        invitationRepository.deleteAll();
        String expiredToken = "expired-invitation-token";
        Instant now = Instant.now();
        invitationRepository.saveAndFlush(new OrganizationInvitation(
                organizationRepository.findById(organizationId).orElseThrow(),
                owner,
                invitedUser.getEmail(),
                MembershipRole.MEMBER,
                tokenService.hash(expiredToken),
                now.minus(Duration.ofDays(8)),
                now.minusSeconds(1)));

        acceptInvitation(login(invitedUser.getEmail()), expiredToken)
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.detail").value("Organization invitation has expired"));
        assertEquals(1, invitationRepository.count());
    }

    @Test
    void deletingOrganizationCascadesPendingInvitations() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        createInvitation(ownerSession, organizationId, "pending@example.com", "MEMBER");

        mockMvc.perform(delete("/api/organizations/{organizationId}", organizationId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, invitationRepository.count());
        assertFalse(organizationRepository.existsById(organizationId));
    }

    @Test
    void invitationSurvivesWhenOriginalInviterDeletesAccount() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User successor = saveUser("Successor", "successor@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, successor.getEmail());
        TestInvitation invitation = createInvitation(
                ownerSession, organizationId, "invited@example.com", "MEMBER");

        mockMvc.perform(post("/api/organizations/{organizationId}/ownership-transfer", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newOwnerUserId":%d}
                                """.formatted(successor.getId())))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/users/{userId}", owner.getId())
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        OrganizationInvitation stored = invitationRepository.findById(invitation.id()).orElseThrow();
        assertNull(stored.getInvitedBy());
        assertEquals("invited@example.com", stored.getEmail());
    }

    @Test
    void redactsInvitationTokensFromStringRepresentations() {
        String secret = "raw-secret-invitation-token";
        AcceptOrganizationInvitationRequest request = new AcceptOrganizationInvitationRequest(secret);
        CreatedOrganizationInvitationResponse response = new CreatedOrganizationInvitationResponse(
                new OrganizationInvitationResponse(
                        1L,
                        2L,
                        "invited@example.com",
                        MembershipRole.MEMBER,
                        3L,
                        Instant.now(),
                        Instant.now().plus(Duration.ofDays(7))),
                secret);

        assertFalse(request.toString().contains(secret));
        assertFalse(response.toString().contains(secret));
        assertTrue(request.toString().contains("[REDACTED]"));
        assertTrue(response.toString().contains("[REDACTED]"));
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

    private void addMember(MockHttpSession ownerSession, long organizationId, String email) throws Exception {
        mockMvc.perform(post("/api/organizations/{organizationId}/members", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","role":"MEMBER"}
                                """.formatted(email)))
                .andExpect(status().isCreated());
    }

    private TestInvitation createInvitation(
            MockHttpSession ownerSession,
            long organizationId,
            String email,
            String role) throws Exception {
        MvcResult result = performCreateInvitation(ownerSession, organizationId, email, role)
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.invitation.id");
        String token = JsonPath.read(body, "$.token");
        return new TestInvitation(id.longValue(), token);
    }

    private org.springframework.test.web.servlet.ResultActions performCreateInvitation(
            MockHttpSession session,
            long organizationId,
            String email,
            String role) throws Exception {
        return mockMvc.perform(post("/api/organizations/{organizationId}/invitations", organizationId)
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","role":"%s"}
                        """.formatted(email, role)));
    }

    private org.springframework.test.web.servlet.ResultActions acceptInvitation(
            MockHttpSession session,
            String token) throws Exception {
        return mockMvc.perform(post("/api/invitations/accept")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"token":"%s"}
                        """.formatted(token)));
    }

    private record TestInvitation(long id, String token) {
    }
}
