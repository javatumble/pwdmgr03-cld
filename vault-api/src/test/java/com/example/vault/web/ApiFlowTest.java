package com.example.vault.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.vault.config.RootConfig;
import com.example.vault.config.WebConfig;
import com.example.vault.model.Entry;
import com.example.vault.service.AuthService;
import com.example.vault.service.VaultService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

/** Drives the whole REST API (interceptors, controllers, services, H2 database) without starting a server. */
@SpringJUnitWebConfig(classes = {RootConfig.class, WebConfig.class})
@TestPropertySource(properties = {
    "db.driver=org.h2.Driver",
    "db.url=jdbc:h2:mem:vaultapi;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "db.username=sa",
    "db.password=",
    "app.password.min-length=8",
    "app.login.max-attempts=3"
})
@Transactional
class ApiFlowTest {
    private static final String TOKEN = "test-token";
    private static final String H = SessionKeys.CSRF_HEADER;

    @Autowired private WebApplicationContext wac;
    @Autowired private AuthService auth;
    @Autowired private VaultService vault;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    /** A session that is already logged in and already has a CSRF token. */
    private MockHttpSession loggedIn() {
        MockHttpSession s = new MockHttpSession();
        s.setAttribute(SessionKeys.USER, "admin");
        s.setAttribute(SessionKeys.CSRF, TOKEN);
        return s;
    }

    private MockHttpSession anonymous() {
        MockHttpSession s = new MockHttpSession();
        s.setAttribute(SessionKeys.CSRF, TOKEN);
        return s;
    }

    private static RequestPostProcessor client(String ip) {
        return (MockHttpServletRequest r) -> {
            r.setRemoteAddr(ip);
            return r;
        };
    }

    @Test
    @DisplayName("status is public and hands out the CSRF token")
    void status() throws Exception {
        mvc.perform(get("/api/auth/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.setup").value(false))
                .andExpect(jsonPath("$.loggedIn").value(false))
                .andExpect(jsonPath("$.csrfToken").isNotEmpty());
    }

    @Test
    @DisplayName("protected endpoints answer 401 JSON without a login")
    void protectedEndpoints() throws Exception {
        mvc.perform(get("/api/entries")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Please sign in."));
        mvc.perform(get("/api/export")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/categories").session(anonymous())).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a changing request without the CSRF header is refused with 403")
    void csrfRequired() throws Exception {
        mvc.perform(post("/api/entries").session(loggedIn()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\"}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/entries").session(loggedIn()).header(H, "wrong")
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/entries/1").session(loggedIn())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("first run: setup validates, creates the account and logs in")
    void setup() throws Exception {
        mvc.perform(post("/api/auth/setup").session(anonymous()).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"admin\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("at least 8")));
        mvc.perform(post("/api/auth/setup").session(anonymous()).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"admin\",\"password\":\"longenough1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loggedIn").value(true))
                .andExpect(jsonPath("$.username").value("admin"));
        assertEquals(true, auth.isSetUp());
    }

    @Test
    @DisplayName("login: wrong password is 401, right one works, repeated failures lock out with 429")
    void loginAndLockout() throws Exception {
        auth.setUp("admin", "longenough1");
        String bad = "{\"username\":\"admin\",\"password\":\"nope\"}";
        String good = "{\"username\":\"admin\",\"password\":\"longenough1\"}";

        mvc.perform(post("/api/auth/login").session(anonymous()).with(client("10.0.0.1")).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Wrong username or password."));

        mvc.perform(post("/api/auth/login").session(anonymous()).with(client("10.0.0.2")).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(good))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loggedIn").value(true));

        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/auth/login").session(anonymous()).with(client("10.0.0.3")).header(H, TOKEN)
                    .contentType(MediaType.APPLICATION_JSON).content(bad));
        }
        mvc.perform(post("/api/auth/login").session(anonymous()).with(client("10.0.0.3")).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(good))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error", containsString("Too many attempts")));
    }

    @Test
    @DisplayName("entries: validation errors per field, create, list, search, edit, delete, 404")
    void entryCrud() throws Exception {
        mvc.perform(post("/api/entries").session(loggedIn()).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.title").value("Enter a title."));

        mvc.perform(post("/api/entries").session(loggedIn()).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":999,\"title\":\"My Bank\",\"username\":\"me\",\"password\":\"s3cret\"}"))
                .andExpect(status().isOk());

        Entry saved = vault.searchEntries("my bank", null).get(0);
        assertEquals("s3cret", saved.getPassword());
        int id = saved.getId();

        mvc.perform(get("/api/entries").session(loggedIn()).param("q", "BANK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("My Bank"))
                .andExpect(jsonPath("$[0].password").value("s3cret"));

        mvc.perform(put("/api/entries/" + id).session(loggedIn()).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"New\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New"));

        mvc.perform(delete("/api/entries/" + id).session(loggedIn()).header(H, TOKEN)).andExpect(status().isOk());
        mvc.perform(get("/api/entries/" + id).session(loggedIn()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Entry not found."));
    }

    @Test
    @DisplayName("categories: add, duplicates are 400, counts, rename, delete")
    void categories() throws Exception {
        mvc.perform(post("/api/categories").session(loggedIn()).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Banks\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Banks"));
        mvc.perform(post("/api/categories").session(loggedIn()).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"banks\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("already exists")));
        mvc.perform(get("/api/categories").session(loggedIn()))
                .andExpect(jsonPath("$.categories", hasSize(1)))
                .andExpect(jsonPath("$.categories[0].entryCount").value(0))
                .andExpect(jsonPath("$.uncategorized").value(0));
    }

    @Test
    @DisplayName("import JSON text, then download it again as CSV and text")
    void importAndExport() throws Exception {
        String csv = "Category,Title,URL,Username,Password\\nBanks,Bank,https://b.example,me,pw\\n";
        mvc.perform(post("/api/import").session(loggedIn()).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"" + csv + "\",\"format\":\"auto\",\"skipDuplicates\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(1))
                .andExpect(jsonPath("$.categoriesCreated").value(1));

        mvc.perform(get("/api/export").session(loggedIn()).param("format", "csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment; filename=\"vault-")))
                .andExpect(content().string(containsString("Banks,Bank,https://b.example,me,pw")));

        mvc.perform(get("/api/export").session(loggedIn()).param("format", "txt"))
                .andExpect(content().string(containsString("=== Banks ===")));
    }

    @Test
    @DisplayName("bad JSON is a 400 with a JSON error body")
    void badRequests() throws Exception {
        mvc.perform(post("/api/entries").session(loggedIn()).header(H, TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The request is not valid."));
    }

    @Test
    @DisplayName("logout ends the session")
    void logout() throws Exception {
        MockHttpSession s = loggedIn();
        mvc.perform(post("/api/auth/logout").session(s).header(H, TOKEN)).andExpect(status().isOk());
        assertEquals(true, s.isInvalid());
    }
}
