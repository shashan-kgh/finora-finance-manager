package com.finora;

import com.finora.FinoraModels.User;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

/** Login and session security filter. */
public class LoginFilter implements Filter {

    private final FinoraDAO dao = new FinoraDAO();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        // Step 1: Check existing HTTP Session
        HttpSession session = httpRequest.getSession(false);
        User currentUser = (session == null) ? null : (User) session.getAttribute("user");

        // Step 2: If no active session, attempt Remember Me cookie auto-login
        if (currentUser == null) {
            try {
                Cookie rememberCookie = findCookie(httpRequest, "finora_remember");
                if (rememberCookie != null && rememberCookie.getValue() != null) {
                    currentUser = dao.findRememberedUser(rememberCookie.getValue());
                    if (currentUser != null) {
                        // Restore user in a new session
                        httpRequest.getSession(true).setAttribute("user", currentUser);
                        httpRequest.changeSessionId();
                    }
                }
            } catch (Exception ignored) {
                // Any cookie parsing or database error silently falls through to redirect
            }
        }

        // Step 3: Enforce security gate
        if (currentUser == null) {
            // Not authenticated: redirect to public login page
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/login");
        } else {
            // Authenticated: allow request to proceed to the destination servlet
            chain.doFilter(request, response);
        }
    }

    /**
     * Helper to search request cookies for a specific cookie name.
     */
    private Cookie findCookie(HttpServletRequest request, String cookieName) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if (cookieName.equals(c.getName())) {
                    return c;
                }
            }
        }
        return null;
    }
}
