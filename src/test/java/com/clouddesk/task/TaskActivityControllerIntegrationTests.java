package com.clouddesk.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class TaskActivityControllerIntegrationTests {

    private static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = "{noop}" + PASSWORD;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskActivityRepository activityRepository;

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
        activityRepository.deleteAll();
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
    void taskCreationRecordsImmutableActivity() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Prepare demo");

        mockMvc.perform(get(activityPath(), organizationId, projectId, taskId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].taskId").value(taskId))
                .andExpect(jsonPath("$.content[0].actor.id").value(owner.getId()))
                .andExpect(jsonPath("$.content[0].actor.name").value("Owner"))
                .andExpect(jsonPath("$.content[0].type").value("TASK_CREATED"))
                .andExpect(jsonPath("$.content[0].description").value("Task created"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void updatesAssignmentAndStatusWithNewestFirstPagination() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Prepare demo");

        mockMvc.perform(patch(taskPath() + "/{taskId}", organizationId, projectId, taskId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Prepare launch demo",
                                  "description":"Ready for review",
                                  "priority":"HIGH",
                                  "assigneeUserId":%d,
                                  "dueDate":"2026-12-01",
                                  "version":0
                                }
                                """.formatted(member.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(patch(taskPath() + "/{taskId}/status", organizationId, projectId, taskId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS","version":1}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get(activityPath(), organizationId, projectId, taskId)
                        .session(login(member.getEmail()))
                        .param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].type").value("STATUS_CHANGED"))
                .andExpect(jsonPath("$.content[0].description").value(
                        "Status changed from TODO to IN_PROGRESS"))
                .andExpect(jsonPath("$.content[1].type").value("ASSIGNEE_CHANGED"))
                .andExpect(jsonPath("$.content[1].description").value(
                        "Assignee changed from Unassigned to Member"))
                .andExpect(jsonPath("$.content[2].type").value("TASK_UPDATED"))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get(activityPath(), organizationId, projectId, taskId)
                        .session(ownerSession)
                        .param("page", "1")
                        .param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].type").value("TASK_CREATED"))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void commentCreationAndDeletionRecordMemberActivity() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Prepare demo");
        MockHttpSession memberSession = login(member.getEmail());
        long commentId = createComment(
                memberSession, organizationId, projectId, taskId, "Progress update");

        mockMvc.perform(delete(commentPath() + "/{commentId}",
                        organizationId, projectId, taskId, commentId)
                        .session(memberSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(activityPath(), organizationId, projectId, taskId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].type").value("COMMENT_DELETED"))
                .andExpect(jsonPath("$.content[0].actor.id").value(member.getId()))
                .andExpect(jsonPath("$.content[1].type").value("COMMENT_CREATED"))
                .andExpect(jsonPath("$.content[1].actor.id").value(member.getId()))
                .andExpect(jsonPath("$.content[2].type").value("TASK_CREATED"));
    }

    @Test
    void enforcesMembershipNestedBoundariesAndPageLimits() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User outsider = saveUser("Outsider", "outsider@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long firstTaskId = createTask(ownerSession, organizationId, projectId, "First task");
        long secondTaskId = createTask(ownerSession, organizationId, projectId, "Second task");

        mockMvc.perform(get(activityPath(), organizationId, projectId, firstTaskId)
                        .session(login(outsider.getEmail())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(activityPath(), organizationId, projectId, firstTaskId)
                        .session(ownerSession)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(activityPath(), organizationId, projectId, firstTaskId)
                        .session(ownerSession)
                        .param("size", "101"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(activityPath(), organizationId, projectId + 999, secondTaskId)
                        .session(ownerSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void archivedHistoryIsReadableAndDeletedActorIsPreservedAsNull() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Prepare demo");
        MockHttpSession memberSession = login(member.getEmail());
        createComment(memberSession, organizationId, projectId, taskId, "Keep this event");

        mockMvc.perform(delete("/api/users/{id}", member.getId())
                        .session(memberSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());
        archiveProject(ownerSession, organizationId, projectId);

        mockMvc.perform(get(activityPath(), organizationId, projectId, taskId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].type").value("COMMENT_CREATED"))
                .andExpect(jsonPath("$.content[0].actor").doesNotExist())
                .andExpect(jsonPath("$.content[1].type").value("TASK_CREATED"));

        mockMvc.perform(delete("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, projectId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());
        assertEquals(0, activityRepository.count());
    }

    private String taskPath() {
        return "/api/organizations/{organizationId}/projects/{projectId}/tasks";
    }

    private String commentPath() {
        return taskPath() + "/{taskId}/comments";
    }

    private String activityPath() {
        return taskPath() + "/{taskId}/activities";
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
        MvcResult result = mockMvc.perform(post(taskPath(), organizationId, projectId)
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
        MvcResult result = mockMvc.perform(post(commentPath(), organizationId, projectId, taskId)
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
