package com.example.vault.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Protects every changing request (POST, PUT, DELETE) against cross-site request forgery. The session holds a
 * random token; GET /api/auth/status hands it to our own page, which sends it back in the X-CSRF-Token header.
 * A request without the matching header is rejected with 403.
 */
public class CsrfInterceptor implements HandlerInterceptor {
    private final SecureRandom random = new SecureRandom();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        HttpSession session = request.getSession(true);
        String token = (String) session.getAttribute(SessionKeys.CSRF);
        if (token == null) {
            byte[] bytes = new byte[24];
            random.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(SessionKeys.CSRF, token);
        }
        String method = request.getMethod();
        boolean safe = "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)
                || "OPTIONS".equalsIgnoreCase(method);
        if (!safe) {
            String sent = request.getHeader(SessionKeys.CSRF_HEADER);
            boolean ok = sent != null && MessageDigest.isEqual(
                    sent.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8));
            if (!ok) {
                JsonErrors.send(response, HttpServletResponse.SC_FORBIDDEN,
                        "Missing or wrong security token. Reload the page and try again.");
                return false;
            }
        }
        return true;
    }
}
