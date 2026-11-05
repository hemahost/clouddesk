package com.clouddesk.task;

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
class TaskCommentControllerIntegrationTests {

    private static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = "{noop}" + PASSWORD;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskCommentRepository commentRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void clearDatabase() {
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        membershipRepository.deleteAll();
        organizationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @AfterEach
    void cleanDatabaseAfterTest() {
        clearDatabase();
    }

    @Test
    void memberCreatesCommentsAndOrganizationMemberListsChronologically() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Prepare demo");
        MockHttpSession memberSession = login(member.getEmail());

        MvcResult first = mockMvc.perform(post(commentCollectionPath(), organizationId, projectId, taskId)
                        .session(memberSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body":"  First update  "}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern(
                        "/api/organizations/%d/projects/%d/tasks/%d/comments/\\d+"
                                .formatted(organizationId, projectId, taskId))))
                .andExpect(jsonPath("$.author.id").value(member.getId()))
                .andExpect(jsonPath("$.author.name").value("Member"))
                .andExpect(jsonPath("$.body").value("First update"))
                .andReturn();
        long firstCommentId = idFromLocation(first);
        long secondCommentId = createComment(memberSession, organizationId, projectId, taskId, "Second update");

        mockMvc.perform(get(commentCollectionPath(), organizationId, projectId, taskId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(firstCommentId))
                .andExpect(jsonPath("$.content[1].id").value(secondCommentId))
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get(commentCollectionPath(), organizationId, projectId, taskId)
                        .session(ownerSession)
                        .param("page", "1")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(secondCommentId))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void onlyAuthorOrManagerDeletesComment() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User author = saveUser("Author", "author@example.com");
        User otherMember = saveUser("Other", "other@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, author.getEmail(), "MEMBER");
        addMember(ownerSession, organizationId, otherMember.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Prepare demo");
        MockHttpSession authorSession = login(author.getEmail());
        long commentId = createComment(authorSession, organizationId, projectId, taskId, "Author note");

        mockMvc.perform(delete(commentItemPath(), organizationId, projectId, taskId, commentId)
                        .session(login(otherMember.getEmail()))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete(commentItemPath(), organizationId, projectId, taskId, commentId)
                        .session(authorSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        long managerDeletedId = createComment(
                authorSession, organizationId, projectId, taskId, "Manager can remove this");
        mockMvc.perform(delete(commentItemPath(), organizationId, projectId, taskId, managerDeletedId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());
        assertEquals(0, commentRepository.count());
    }

    @Test
    void enforcesMembershipAndNestedCommentBoundaries() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User outsider = saveUser("Outsider", "outsider@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long firstTaskId = createTask(ownerSession, organizationId, projectId, "First task");
        long secondTaskId = createTask(ownerSession, organizationId, projectId, "Second task");
        long commentId = createComment(ownerSession, organizationId, projectId, firstTaskId, "Private note");

        mockMvc.perform(get(commentCollectionPath(), organizationId, projectId, firstTaskId)
                        .session(login(outsider.getEmail())))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete(commentItemPath(), organizationId, projectId, secondTaskId, commentId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNotFound());
        assertEquals(1, commentRepository.count());
    }

    @Test
    void validatesCommentCsrfAndMakesArchivedProjectDiscussionReadOnly() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Prepare demo");

        mockMvc.perform(post(commentCollectionPath(), organizationId, projectId, taskId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.body").exists());

        mockMvc.perform(post(commentCollectionPath(), organizationId, projectId, taskId)
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body":"Missing CSRF"}
                                """))
                .andExpect(status().isForbidden());

        long commentId = createComment(ownerSession, organizationId, projectId, taskId, "Existing note");
        archiveProject(ownerSession, organizationId, projectId);

        mockMvc.perform(get(commentCollectionPath(), organizationId, projectId, taskId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(post(commentCollectionPath(), organizationId, projectId, taskId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body":"New note"}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(delete(commentItemPath(), organizationId, projectId, taskId, commentId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isConflict());
    }

    @Test
    void projectDeletionCascadesComments() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Prepare demo");
        createComment(ownerSession, organizationId, projectId, taskId, "Temporary note");

        mockMvc.perform(delete("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, projectId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, commentRepository.count());
    }

    @Test
    void deletingCommentAuthorPreservesDiscussion() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Prepare demo");
        MockHttpSession memberSession = login(member.getEmail());
        createComment(memberSession, organizationId, projectId, taskId, "Keep this context");

        mockMvc.perform(delete("/api/users/{id}", member.getId())
                        .session(memberSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(commentCollectionPath(), organizationId, projectId, taskId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].author").doesNotExist())
                .andExpect(jsonPath("$.content[0].body").value("Keep this context"));
    }

    private String commentCollectionPath() {
        return "/api/organizations/{organizationId}/projects/{projectId}/tasks/{taskId}/comments";
    }

    private String commentItemPath() {
        return commentCollectionPath() + "/{commentId}";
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

    private long createProject(MockHttpSession session, long organizationId, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations/{organizationId}/projects", organizationId)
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

    private long createTask(
            MockHttpSession session,
            long organizationId,
            long projectId,
            String title) throws Exception {
        MvcResult result = mockMvc.perform(post(
                        "/api/organizations/{organizationId}/projects/{projectId}/tasks",
                        organizationId, projectId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s"}
                                """.formatted(title)))
                .andExpect(status().isCreated())
                .andReturn();
        return idFromLocation(result);
    }

    private long createComment(
            MockHttpSession session,
            long organizationId,
            long projectId,
            long taskId,
            String body) throws Exception {
        MvcResult result = mockMvc.perform(post(commentCollectionPath(), organizationId, projectId, taskId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"body":"%s"}
                                """.formatted(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return idFromLocation(result);
    }

    private void archiveProject(
            MockHttpSession session,
            long organizationId,
            long projectId) throws Exception {
        mockMvc.perform(patch("/api/organizations/{organizationId}/projects/{projectId}/status",
                        organizationId, projectId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ARCHIVED"}
                                """))
                .andExpect(status().isOk());
    }

    private long idFromLocation(MvcResult result) {
        String location = result.getResponse().getHeader("Location");
        assertNotNull(location);
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }
}
