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
class TaskControllerIntegrationTests {

    private static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = "{noop}" + PASSWORD;

    @Autowired
    private MockMvc mockMvc;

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
    void ownerCreatesTaskWithLifecycleDefaults() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");

        mockMvc.perform(post(taskCollectionPath(), organizationId, projectId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"  Build login screen  ",
                                  "description":"  Implement the first version  "
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern(
                        "/api/organizations/%d/projects/%d/tasks/\\d+"
                                .formatted(organizationId, projectId))))
                .andExpect(jsonPath("$.projectId").value(projectId))
                .andExpect(jsonPath("$.title").value("Build login screen"))
                .andExpect(jsonPath("$.description").value("Implement the first version"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());

        Task task = taskRepository.findAll().getFirst();
        assertEquals(TaskStatus.TODO, task.getStatus());
        assertEquals(TaskPriority.MEDIUM, task.getPriority());
    }

    @Test
    void adminCreatesTaskAndMemberListsNewestFirst() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User admin = saveUser("Admin", "admin@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, admin.getEmail(), "ADMIN");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");

        long firstTaskId = createTask(ownerSession, organizationId, projectId, "First task", "LOW");
        long secondTaskId = createTask(
                login(admin.getEmail()), organizationId, projectId, "Second task", "HIGH");

        mockMvc.perform(get(taskCollectionPath(), organizationId, projectId)
                        .session(login(member.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(secondTaskId))
                .andExpect(jsonPath("$.content[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.content[1].id").value(firstTaskId))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void memberCannotCreateAndOutsiderCannotListTasks() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        User outsider = saveUser("Outsider", "outsider@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");

        mockMvc.perform(post(taskCollectionPath(), organizationId, projectId)
                        .session(login(member.getEmail()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Forbidden task"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(taskCollectionPath(), organizationId, projectId)
                        .session(login(outsider.getEmail())))
                .andExpect(status().isForbidden());

        assertEquals(0, taskRepository.count());
    }

    @Test
    void organizationScopedProjectLookupPreventsCrossTenantTaskAccess() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long firstOrganizationId = createOrganization(ownerSession, "First Company");
        long secondOrganizationId = createOrganization(ownerSession, "Second Company");
        long projectId = createProject(ownerSession, firstOrganizationId, "Private Project");

        mockMvc.perform(get(taskCollectionPath(), secondOrganizationId, projectId)
                        .session(ownerSession))
                .andExpect(status().isNotFound());

        mockMvc.perform(post(taskCollectionPath(), secondOrganizationId, projectId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Cross tenant task"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void archivedProjectRejectsNewTasksButExistingTasksRemainReadable() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        createTask(ownerSession, organizationId, projectId, "Existing task", "MEDIUM");

        mockMvc.perform(patch("/api/organizations/{organizationId}/projects/{projectId}/status",
                        organizationId, projectId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ARCHIVED"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post(taskCollectionPath(), organizationId, projectId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"New task"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "Archived projects are read-only"));

        mockMvc.perform(get(taskCollectionPath(), organizationId, projectId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void validatesTaskInputCsrfAndProjectDeletionCascade() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");

        mockMvc.perform(post(taskCollectionPath(), organizationId, projectId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists());

        mockMvc.perform(post(taskCollectionPath(), organizationId, projectId)
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Missing CSRF"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(taskCollectionPath(), organizationId, projectId)
                        .session(ownerSession)
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "Page must be zero or greater and size must be between 1 and 100"));

        createTask(ownerSession, organizationId, projectId, "Delete with project", "MEDIUM");
        mockMvc.perform(delete("/api/organizations/{organizationId}/projects/{projectId}",
                        organizationId, projectId)
                        .session(ownerSession)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertEquals(0, taskRepository.count());
    }

    @Test
    void createsAssignedTaskWithDueDateAndMemberGetsIt() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");

        MvcResult result = mockMvc.perform(post(taskCollectionPath(), organizationId, projectId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Prepare demo",
                                  "priority":"HIGH",
                                  "assigneeUserId":%d,
                                  "dueDate":"2026-11-01"
                                }
                                """.formatted(member.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignee.id").value(member.getId()))
                .andExpect(jsonPath("$.assignee.name").value("Member"))
                .andExpect(jsonPath("$.dueDate").value("2026-11-01"))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn();
        long taskId = idFromLocation(result);

        mockMvc.perform(get(taskCollectionPath() + "/{taskId}", organizationId, projectId, taskId)
                        .session(login(member.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.assignee.email").value(member.getEmail()));
    }

    @Test
    void updatesTaskDetailsAndRejectsStaleVersion() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Original", "LOW");

        String updateBody = """
                {
                  "title":"  Updated task  ",
                  "description":"  Ready for review  ",
                  "priority":"HIGH",
                  "assigneeUserId":%d,
                  "dueDate":"2026-12-15",
                  "version":0
                }
                """.formatted(member.getId());

        mockMvc.perform(patch(taskCollectionPath() + "/{taskId}", organizationId, projectId, taskId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated task"))
                .andExpect(jsonPath("$.description").value("Ready for review"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.assignee.id").value(member.getId()))
                .andExpect(jsonPath("$.dueDate").value("2026-12-15"))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(patch(taskCollectionPath() + "/{taskId}", organizationId, projectId, taskId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "Task was changed by another request; reload it and try again"));
    }

    @Test
    void changesStatusAndFiltersProjectTasks() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long matchingTaskId = createAssignedTask(
                ownerSession, organizationId, projectId, "Matching task", "LOW", member.getId());
        createTask(ownerSession, organizationId, projectId, "Other task", "HIGH");

        mockMvc.perform(patch(taskCollectionPath() + "/{taskId}/status",
                        organizationId, projectId, matchingTaskId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS","version":0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(get(taskCollectionPath(), organizationId, projectId)
                        .session(login(member.getEmail()))
                        .param("status", "IN_PROGRESS")
                        .param("priority", "LOW")
                        .param("assigneeUserId", member.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(matchingTaskId))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void enforcesAssigneeTenantAndNestedTaskBoundaries() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User outsider = saveUser("Outsider", "outsider@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        long firstProjectId = createProject(ownerSession, organizationId, "First Project");
        long secondProjectId = createProject(ownerSession, organizationId, "Second Project");
        long taskId = createTask(ownerSession, organizationId, firstProjectId, "Private task", "MEDIUM");

        mockMvc.perform(post(taskCollectionPath(), organizationId, firstProjectId)
                        .session(ownerSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Invalid assignment","assigneeUserId":%d}
                                """.formatted(outsider.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "Task assignee must be a member of the organization"));

        mockMvc.perform(get(taskCollectionPath() + "/{taskId}",
                        organizationId, secondProjectId, taskId)
                        .session(ownerSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void memberCannotMutateAndManagerDeletesCurrentTaskVersion() throws Exception {
        User owner = saveUser("Owner", "owner@example.com");
        User member = saveUser("Member", "member@example.com");
        MockHttpSession ownerSession = login(owner.getEmail());
        long organizationId = createOrganization(ownerSession, "CloudDesk Ltd");
        addMember(ownerSession, organizationId, member.getEmail(), "MEMBER");
        long projectId = createProject(ownerSession, organizationId, "Customer Portal");
        long taskId = createTask(ownerSession, organizationId, projectId, "Delete me", "MEDIUM");
        MockHttpSession memberSession = login(member.getEmail());

        mockMvc.perform(patch(taskCollectionPath() + "/{taskId}/status",
                        organizationId, projectId, taskId)
                        .session(memberSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"DONE","version":0}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete(taskCollectionPath() + "/{taskId}", organizationId, projectId, taskId)
                        .session(ownerSession)
                        .with(csrf())
                        .param("version", "0"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(taskCollectionPath() + "/{taskId}", organizationId, projectId, taskId)
                        .session(ownerSession))
                .andExpect(status().isNotFound());
    }

    private String taskCollectionPath() {
        return "/api/organizations/{organizationId}/projects/{projectId}/tasks";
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
            String title,
            String priority) throws Exception {
        MvcResult result = mockMvc.perform(post(taskCollectionPath(), organizationId, projectId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","priority":"%s"}
                                """.formatted(title, priority)))
                .andExpect(status().isCreated())
                .andReturn();
        return idFromLocation(result);
    }

    private long createAssignedTask(
            MockHttpSession session,
            long organizationId,
            long projectId,
            String title,
            String priority,
            long assigneeUserId) throws Exception {
        MvcResult result = mockMvc.perform(post(taskCollectionPath(), organizationId, projectId)
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","priority":"%s","assigneeUserId":%d}
                                """.formatted(title, priority, assigneeUserId)))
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
