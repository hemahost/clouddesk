package com.clouddesk.organization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    @Test
    void ownerAddsRegisteredMemberAndMembersCanViewDirectory() throws Exception {
        User owner = saveUser("Zoe Owner", "owner@example.com");
        User member = saveUser("Ada Member", "ada@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");

        mockMvc.perform(post("/api/organizations/{organizationId}/members", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ADA@EXAMPLE.COM","role":"MEMBER"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "/api/organizations/%d/members/%d".formatted(organizationId, member.getId())))
                .andExpect(jsonPath("$.userId").value(member.getId()))
                .andExpect(jsonPath("$.name").value("Ada Member"))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.joinedAt").isNotEmpty());

        MockHttpSession memberSession = login(member.getEmail());
        mockMvc.perform(get("/api/organizations/{organizationId}/members", organizationId)
                        .session(memberSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Ada Member"))
                .andExpect(jsonPath("$[0].role").value("MEMBER"))
                .andExpect(jsonPath("$[1].name").value("Zoe Owner"))
                .andExpect(jsonPath("$[1].role").value("OWNER"));
    }

    @Test
    void nonOwnerCannotAddMembers() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        User target = saveUser("Target", "target@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");

        MockHttpSession memberSession = login(member.getEmail());
        mockMvc.perform(post("/api/organizations/{organizationId}/members", organizationId)
                        .session(memberSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","role":"MEMBER"}
                                """.formatted(target.getEmail())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Access is denied"));

        assertEquals(2, membershipRepository.count());
    }

    @Test
    void outsiderCannotViewOrganizationMembers() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User outsider = saveUser("Outsider", "outsider@example.com");
        long organizationId = createOrganization(login(owner.getEmail()), "Private Company");

        mockMvc.perform(get("/api/organizations/{organizationId}/members", organizationId)
                        .session(login(outsider.getEmail())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Access is denied"));
    }

    @Test
    void rejectsDuplicateMembership() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");

        mockMvc.perform(post("/api/organizations/{organizationId}/members", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","role":"ADMIN"}
                                """.formatted(member.getEmail())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "This user is already a member of the organization"));
    }

    @Test
    void rejectsOwnerRoleAndUnknownUser() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User target = saveUser("Target", "target@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");

        mockMvc.perform(post("/api/organizations/{organizationId}/members", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","role":"OWNER"}
                                """.formatted(target.getEmail())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "OWNER cannot be assigned through the member endpoint"));

        mockMvc.perform(post("/api/organizations/{organizationId}/members", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"missing@example.com","role":"MEMBER"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No user was found with that email"));
    }

    @Test
    void ownerChangesMemberRole() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");

        mockMvc.perform(patch("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, member.getId())
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"ADMIN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(member.getId()))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        OrganizationMembership updated = membershipRepository
                .findByOrganization_IdAndUser_Id(organizationId, member.getId())
                .orElseThrow();
        assertEquals(MembershipRole.ADMIN, updated.getRole());
    }

    @Test
    void ownerRemovesMemberAndAccessEndsImmediately() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        MockHttpSession memberSession = login(member.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");

        mockMvc.perform(delete("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, member.getId())
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/organizations/{organizationId}/members", organizationId)
                        .session(memberSession))
                .andExpect(status().isForbidden());

        assertEquals(1, membershipRepository.count());
    }

    @Test
    void nonOwnerCannotChangeOrRemoveMembers() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User admin = saveUser("Admin", "admin@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, admin.getEmail(), "ADMIN");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        MockHttpSession adminSession = login(admin.getEmail());

        mockMvc.perform(patch("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, member.getId())
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"ADMIN"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, member.getId())
                        .session(adminSession)
                        .with(csrf()))
                .andExpect(status().isForbidden());

        assertEquals(3, membershipRepository.count());
    }

    @Test
    void protectsOwnerMembershipFromRoleChangesAndRemoval() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");

        mockMvc.perform(patch("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, owner.getId())
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"MEMBER"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "Transfer ownership before changing or removing an organization owner"));

        mockMvc.perform(delete("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, owner.getId())
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isConflict());

        assertEquals(MembershipRole.OWNER, membershipRepository
                .findByOrganization_IdAndUser_Id(organizationId, owner.getId())
                .orElseThrow()
                .getRole());
    }

    @Test
    void rejectsInvalidRoleAndMissingMembership() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");

        mockMvc.perform(patch("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, member.getId())
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"OWNER"}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, member.getId())
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.role").exists());

        mockMvc.perform(delete("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, 999999L)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Organization membership was not found"));

        assertEquals(MembershipRole.MEMBER, membershipRepository
                .findByOrganization_IdAndUser_Id(organizationId, member.getId())
                .orElseThrow()
                .getRole());
    }

    @Test
    void cannotManageMembershipFromAnotherOrganization() throws Exception {
        User firstOwner = saveUser("First Owner", "first-owner@example.com");
        User secondOwner = saveUser("Second Owner", "second-owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession firstOwnerSession = login(firstOwner.getEmail());
        MockHttpSession secondOwnerSession = login(secondOwner.getEmail());
        long firstOrganizationId = createOrganization(firstOwnerSession, "First Company");
        long secondOrganizationId = createOrganization(secondOwnerSession, "Second Company");
        addMember(secondOwnerSession, secondOrganizationId, member.getEmail(), "MEMBER");

        mockMvc.perform(delete("/api/organizations/{organizationId}/members/{userId}",
                        firstOrganizationId, member.getId())
                        .session(firstOwnerSession)
                        .with(csrf()))
                .andExpect(status().isNotFound());

        assertTrue(membershipRepository
                .existsByOrganization_IdAndUser_Id(secondOrganizationId, member.getId()));
    }

    @Test
    void transfersOwnershipAtomically() throws Exception {
        User previousOwner = saveUser("Previous Owner", "previous@example.com");
        User successor = saveUser("Successor", "successor@example.com");
        MockHttpSession previousOwnerSession = login(previousOwner.getEmail());
        long organizationId = createOrganization(previousOwnerSession, "CloudDesk Ltd");
        addMember(previousOwnerSession, organizationId, successor.getEmail(), "MEMBER");

        mockMvc.perform(post("/api/organizations/{organizationId}/ownership-transfer", organizationId)
                        .session(previousOwnerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newOwnerUserId":%d}
                                """.formatted(successor.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previousOwner.userId").value(previousOwner.getId()))
                .andExpect(jsonPath("$.previousOwner.role").value("ADMIN"))
                .andExpect(jsonPath("$.newOwner.userId").value(successor.getId()))
                .andExpect(jsonPath("$.newOwner.role").value("OWNER"));

        mockMvc.perform(post("/api/organizations/{organizationId}/members", organizationId)
                        .session(previousOwnerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nobody@example.com","role":"MEMBER"}
                                """))
                .andExpect(status().isForbidden());

        MockHttpSession successorSession = login(successor.getEmail());
        mockMvc.perform(delete("/api/organizations/{organizationId}/members/{userId}",
                        organizationId, previousOwner.getId())
                        .session(successorSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(MembershipRole.OWNER, membershipRepository
                .findByOrganization_IdAndUser_Id(organizationId, successor.getId())
                .orElseThrow()
                .getRole());
    }

    @Test
    void rejectsInvalidOwnershipTransfers() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        User outsider = saveUser("Outsider", "outsider@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");

        mockMvc.perform(post("/api/organizations/{organizationId}/ownership-transfer", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newOwnerUserId":%d}
                                """.formatted(owner.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "The new owner must be a different organization member"));

        mockMvc.perform(post("/api/organizations/{organizationId}/ownership-transfer", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newOwnerUserId":%d}
                                """.formatted(outsider.getId())))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/organizations/{organizationId}/ownership-transfer", organizationId)
                        .session(login(member.getEmail()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"newOwnerUserId":%d}
                                """.formatted(owner.getId())))
                .andExpect(status().isForbidden());

        assertEquals(MembershipRole.OWNER, membershipRepository
                .findByOrganization_IdAndUser_Id(organizationId, owner.getId())
                .orElseThrow()
                .getRole());
    }

    @Test
    void ownerRenamesOrganization() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "Old Name");

        mockMvc.perform(patch("/api/organizations/{organizationId}", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  New Company Name  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(organizationId))
                .andExpect(jsonPath("$.name").value("New Company Name"))
                .andExpect(jsonPath("$.role").value("OWNER"));

        assertEquals("New Company Name", organizationRepository.findById(organizationId)
                .orElseThrow()
                .getName());
    }

    @Test
    void ownerDeletesOrganizationAndMemberships() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "Delete Company");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");

        mockMvc.perform(delete("/api/organizations/{organizationId}", organizationId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, organizationRepository.count());
        assertEquals(0, membershipRepository.count());
        assertEquals(2, userRepository.count());
    }

    @Test
    void nonOwnerCannotRenameOrDeleteOrganization() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "Protected Company");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        MockHttpSession memberSession = login(member.getEmail());

        mockMvc.perform(patch("/api/organizations/{organizationId}", organizationId)
                        .session(memberSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Forbidden Rename"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/organizations/{organizationId}", organizationId)
                        .session(memberSession)
                        .with(csrf()))
                .andExpect(status().isForbidden());

        assertEquals("Protected Company", organizationRepository.findById(organizationId)
                .orElseThrow()
                .getName());
    }

    @Test
    void rejectsBlankOrganizationRename() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "Original Name");

        mockMvc.perform(patch("/api/organizations/{organizationId}", organizationId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        assertEquals("Original Name", organizationRepository.findById(organizationId)
                .orElseThrow()
                .getName());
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
}
