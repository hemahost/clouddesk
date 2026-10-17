package com.clouddesk.user;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class UserControllerIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void clearUsers() {
        userRepository.deleteAll();
    }

    @Test
    void createsUser() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users")
                        .with(user("test@example.com"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  Grace Hopper  ","email":"GRACE@EXAMPLE.COM"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Grace Hopper"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andReturn();

        String location = result.getResponse().getHeader("Location");
        assertNotNull(location);
        assertTrue(location.startsWith("/api/users/"));
        mockMvc.perform(get(location).with(user("test@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Grace Hopper"))
                .andExpect(jsonPath("$.email").doesNotExist());

        assertTrue(userRepository.findAll().stream()
                .anyMatch(user -> user.getName().equals("Grace Hopper")
                        && user.getEmail().equals("grace@example.com")));
    }

    @Test
    void returnsNotFoundForUnknownUser() throws Exception {
        mockMvc.perform(get("/api/users/9223372036854775807").with(user("test@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User 9223372036854775807 was not found"));
    }

    @Test
    void rejectsInvalidUser() throws Exception {
        long countBefore = userRepository.count();

        mockMvc.perform(post("/api/users")
                        .with(user("test@example.com"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","email":"not-an-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid request data"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        assertEquals(countBefore, userRepository.count());
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/users")
                        .with(user("test@example.com"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Incomplete request\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Malformed JSON request"));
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
    void rejectsDuplicateEmailIgnoringCase() throws Exception {
        mockMvc.perform(post("/api/users")
                        .with(user("test@example.com"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"First User","email":"DUPLICATE@EXAMPLE.COM"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/users")
                        .with(user("test@example.com"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Second User","email":"duplicate@example.com"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A user with this email already exists"));

        assertEquals(1, userRepository.findAll().stream()
                .filter(user -> user.getEmail().equals("duplicate@example.com"))
                .count());
    }

    @Test
    void updatesUser() throws Exception {
        User user = userRepository.saveAndFlush(new User("Old Name", "old@example.com"));

        mockMvc.perform(put("/api/users/{id}", user.getId())
                        .with(user("test@example.com"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  New Name  ","email":"NEW@EXAMPLE.COM"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId()))
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.email").doesNotExist());

        User updated = userRepository.findById(user.getId()).orElseThrow();
        assertEquals("New Name", updated.getName());
        assertEquals("new@example.com", updated.getEmail());
    }

    @Test
    void rejectsInvalidUserUpdate() throws Exception {
        User user = userRepository.saveAndFlush(new User("Original Name", "original@example.com"));

        mockMvc.perform(put("/api/users/{id}", user.getId())
                        .with(user("test@example.com"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","email":"not-an-email"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        User unchanged = userRepository.findById(user.getId()).orElseThrow();
        assertEquals("Original Name", unchanged.getName());
        assertEquals("original@example.com", unchanged.getEmail());
    }

    @Test
    void returnsNotFoundWhenUpdatingUnknownUser() throws Exception {
        mockMvc.perform(put("/api/users/9223372036854775807")
                        .with(user("test@example.com"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Unknown User","email":"unknown@example.com"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User 9223372036854775807 was not found"));
    }

    @Test
    void rejectsUpdateToAnotherUsersEmail() throws Exception {
        User first = userRepository.saveAndFlush(new User("First User", "first@example.com"));
        User second = userRepository.saveAndFlush(new User("Second User", "second@example.com"));

        mockMvc.perform(put("/api/users/{id}", second.getId())
                        .with(user("test@example.com"))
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
    void deletesUser() throws Exception {
        User user = userRepository.saveAndFlush(new User("Delete Me", "delete@example.com"));

        mockMvc.perform(delete("/api/users/{id}", user.getId())
                        .with(user("test@example.com"))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertFalse(userRepository.existsById(user.getId()));
        mockMvc.perform(get("/api/users/{id}", user.getId()).with(user("test@example.com")))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsNotFoundWhenDeletingUnknownUser() throws Exception {
        mockMvc.perform(delete("/api/users/9223372036854775807")
                        .with(user("test@example.com"))
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User 9223372036854775807 was not found"));
    }

    @Test
    void returnsSortedUserPage() throws Exception {
        userRepository.saveAllAndFlush(List.of(
                new User("Alice", "alice@example.com"),
                new User("Charlie", "charlie@example.com"),
                new User("Bob", "bob@example.com")));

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
        mockMvc.perform(get("/api/users")
                        .with(user("test@example.com"))
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Page must be zero or greater"));

        mockMvc.perform(get("/api/users")
                        .with(user("test@example.com"))
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Size must be between 1 and 100"));

        mockMvc.perform(get("/api/users")
                        .with(user("test@example.com"))
                        .param("sortBy", "email"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("sortBy must be id or name"));

        mockMvc.perform(get("/api/users")
                        .with(user("test@example.com"))
                        .param("direction", "sideways"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Direction must be asc or desc"));
    }
}
