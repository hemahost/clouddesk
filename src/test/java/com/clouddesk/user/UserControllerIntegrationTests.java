package com.clouddesk.user;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class UserControllerIntegrationTests {

    private static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = "{noop}" + PASSWORD;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void clearUsers() {
        userRepository.deleteAll();
    }

    @Test
    void registrationIsTheOnlyAccountCreationEndpoint() throws Exception {
        mockMvc.perform(post("/api/users")
                        .with(user("test@example.com"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Grace Hopper","email":"grace@example.com"}
                                """))
                .andExpect(status().isMethodNotAllowed());

        assertEquals(0, userRepository.count());
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception {
        mockMvc.perform(get("/api/users/9223372036854775807").with(user("test@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User 9223372036854775807 was not found"));
    }

    @Test
    void rejectsParametersWithWrongTypes() throws Exception {
        mockMvc.perform(get("/api/users/not-a-number").with(user("test@example.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Parameter 'id' has an invalid value"));

        mockMvc.perform(get("/api/users")
                        .with(user("test@example.com"))
                        .param("page", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Parameter 'page' has an invalid value"));
    }

    @Test
    void updatesOwnAccountAndRefreshesSessionPrincipal() throws Exception {
        User account = saveUser("Old Name", "old@example.com");
        MockHttpSession session = login(account.getEmail());

        mockMvc.perform(put("/api/users/{id}", account.getId())
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  New Name  ","email":"NEW@EXAMPLE.COM"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(account.getId()))
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.email").doesNotExist());

        User updated = userRepository.findById(account.getId()).orElseThrow();
        assertEquals("New Name", updated.getName());
        assertEquals("new@example.com", updated.getEmail());

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.email").value("new@example.com"));
    }

    @Test
    void rejectsInvalidUpdateToOwnAccount() throws Exception {
        User account = saveUser("Original Name", "original@example.com");
        MockHttpSession session = login(account.getEmail());

        mockMvc.perform(put("/api/users/{id}", account.getId())
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","email":"not-an-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        User unchanged = userRepository.findById(account.getId()).orElseThrow();
        assertEquals("Original Name", unchanged.getName());
        assertEquals("original@example.com", unchanged.getEmail());
    }

    @Test
    void rejectsMalformedUpdateJson() throws Exception {
        User account = saveUser("Original Name", "original@example.com");
        MockHttpSession session = login(account.getEmail());

        mockMvc.perform(put("/api/users/{id}", account.getId())
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Incomplete request\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Malformed JSON request"));
    }

    @Test
    void returnsNotFoundWhenAuthenticatedAccountNoLongerExists() throws Exception {
        User account = saveUser("Removed Account", "removed@example.com");
        MockHttpSession session = login(account.getEmail());
        userRepository.deleteById(account.getId());

        mockMvc.perform(put("/api/users/{id}", account.getId())
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Removed Account","email":"removed@example.com"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User %d was not found".formatted(account.getId())));
    }

    @Test
    void rejectsUpdateToAnotherUsersEmail() throws Exception {
        User first = saveUser("First User", "first@example.com");
        User second = saveUser("Second User", "second@example.com");
        MockHttpSession session = login(second.getEmail());

        mockMvc.perform(put("/api/users/{id}", second.getId())
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Second User","email":"FIRST@EXAMPLE.COM"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A user with this email already exists"));

        assertEquals("first@example.com", userRepository.findById(first.getId()).orElseThrow().getEmail());
        assertEquals("second@example.com", userRepository.findById(second.getId()).orElseThrow().getEmail());
    }

    @Test
    void forbidsUpdatingOrDeletingAnotherAccount() throws Exception {
        User signedIn = saveUser("Signed In", "signed-in@example.com");
        User other = saveUser("Other User", "other@example.com");
        MockHttpSession session = login(signedIn.getEmail());

        mockMvc.perform(put("/api/users/{id}", other.getId())
                        .session(session)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Changed","email":"changed@example.com"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Access is denied"));

        mockMvc.perform(delete("/api/users/{id}", other.getId())
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Access is denied"));

        assertEquals("Other User", userRepository.findById(other.getId()).orElseThrow().getName());
    }

    @Test
    void deletesOwnAccountAndEndsSession() throws Exception {
        User account = saveUser("Delete Me", "delete@example.com");
        MockHttpSession session = login(account.getEmail());

        mockMvc.perform(delete("/api/users/{id}", account.getId())
                        .session(session)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertFalse(userRepository.existsById(account.getId()));
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsSortedUserPage() throws Exception {
        userRepository.saveAllAndFlush(List.of(
                new User("Alice", "alice@example.com", PASSWORD_HASH),
                new User("Charlie", "charlie@example.com", PASSWORD_HASH),
                new User("Bob", "bob@example.com", PASSWORD_HASH)));

        mockMvc.perform(get("/api/users")
                        .with(user("test@example.com"))
                        .param("page", "0")
                        .param("size", "2")
                        .param("sortBy", "name")
                        .param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Charlie"))
                .andExpect(jsonPath("$.content[1].name").value("Bob"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/api/users")
                        .with(user("test@example.com"))
                        .param("page", "1")
                        .param("size", "2")
                        .param("sortBy", "name")
                        .param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Alice"))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void rejectsInvalidPaginationParameters() throws Exception {
        mockMvc.perform(get("/api/users").with(user("test@example.com")).param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Page must be zero or greater"));

        mockMvc.perform(get("/api/users").with(user("test@example.com")).param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Size must be between 1 and 100"));

        mockMvc.perform(get("/api/users").with(user("test@example.com")).param("sortBy", "email"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("sortBy must be id or name"));

        mockMvc.perform(get("/api/users").with(user("test@example.com")).param("direction", "sideways"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Direction must be asc or desc"));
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
}
