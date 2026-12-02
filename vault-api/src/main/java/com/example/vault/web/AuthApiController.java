package com.example.vault.web;

import com.example.vault.service.AuthService;
import com.example.vault.service.LoginAttemptTracker;
import com.example.vault.service.VaultException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Account endpoints: status, first-time setup, login, logout, change password. */
@RestController
@RequestMapping("/api/auth")
public class AuthApiController {
    private final AuthService auth;
    private final LoginAttemptTracker attempts;

    public AuthApiController(AuthService auth, LoginAttemptTracker attempts) {
        this.auth = auth;
        this.attempts = attempts;
    }

    /** JSON bodies. Jackson fills these from the request. */
    public static class Credentials {
        private String username;
        private String password;
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    public static class PasswordChange {
        private String current;
        private String next;
        public String getCurrent() { return current; }
        public void setCurrent(String current) { this.current = current; }
        public String getNext() { return next; }
        public void setNext(String next) { this.next = next; }
    }

    private Map<String, Object> status(HttpSession session) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("setup", auth.isSetUp());
        Object user = session.getAttribute(SessionKeys.USER);
        m.put("loggedIn", user != null);
        m.put("username", user);
        m.put("minPasswordLength", auth.getMinLength());
        m.put("csrfToken", session.getAttribute(SessionKeys.CSRF));
        return m;
    }

    /** Public. The page calls this first to learn what to show and to get the CSRF token. */
    @GetMapping("/status")
    public Map<String, Object> status(HttpServletRequest request) {
        return status(request.getSession(true));
    }

    @PostMapping("/setup")
    public Map<String, Object> setup(@RequestBody Credentials body, HttpServletRequest request) {
        auth.setUp(body.getUsername(), body.getPassword());
        return signIn(request, body.getUsername());
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Credentials body, HttpServletRequest request) {
        String client = request.getRemoteAddr();
        if (attempts.isLocked(client)) {
            return error(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many attempts. Try again in " + attempts.minutesLeft(client) + " minute(s).");
        }
        if (!auth.isSetUp() || !auth.authenticate(body.getUsername(), body.getPassword())) {
            attempts.recordFailure(client);
            return error(HttpStatus.UNAUTHORIZED, "Wrong username or password.");
        }
        attempts.reset(client);
        return ResponseEntity.ok(signIn(request, body.getUsername()));
    }

    private Map<String, Object> signIn(HttpServletRequest request, String username) {
        request.getSession(true);
        request.changeSessionId(); // new session id after login blocks "session fixation"
        HttpSession session = request.getSession();
        session.setAttribute(SessionKeys.USER, username.trim());
        return status(session);
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("error", message);
        return ResponseEntity.status(status).body(m);
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        return m;
    }

    /** Needs a logged-in session (see WebConfig: only /status, /setup, /login are public). */
    @PostMapping("/password")
    public Map<String, Object> changePassword(@RequestBody PasswordChange body) {
        auth.changePassword(body.getCurrent(), body.getNext());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        return m;
    }
}
