package com.finora;

import com.finora.FinoraModels.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

/** Authentication controller. */
@WebServlet({"/login", "/register", "/logout"})
public class AuthServlet extends HttpServlet {

    private final FinoraService service = new FinoraService();
    private final FinoraDAO dao = new FinoraDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String path = request.getServletPath();

        if ("/logout".equals(path)) {
            handleLogout(request, response);
        } else if ("/register".equals(path)) {
            // Forward user to registration JSP view
            request.getRequestDispatcher("/WEB-INF/views/register.jsp").forward(request, response);
        } else {
            // Forward user to login JSP view
            request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String path = request.getServletPath();

        if ("/register".equals(path)) {
            handleRegister(request, response);
        } else if ("/logout".equals(path)) {
            handleLogout(request, response);
        } else {
            handleLogin(request, response);
        }
    }

    /**
     * Processes new student registration form submissions.
     */
    private void handleRegister(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            String name = request.getParameter("name");
            String username = request.getParameter("username");
            String dob = request.getParameter("dob");
            String email = request.getParameter("email");
            String phone = request.getParameter("phone");
            String password = request.getParameter("password");
            String confirmPassword = request.getParameter("confirmPassword");

            // Invoke business service to validate and register user
            service.register(name, username, dob, email, phone, password, confirmPassword);

            // On success: redirect to login page with registered=1 parameter
            response.sendRedirect(request.getContextPath() + "/login?registered=1");

        } catch (Exception exception) {
            // On validation error: redisplay registration form with the error message
            request.setAttribute("error", exception.getMessage());
            request.getRequestDispatcher("/WEB-INF/views/register.jsp").forward(request, response);
        }
    }

    /**
     * Processes sign-in form submissions.
     */
    private void handleLogin(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            String identifier = request.getParameter("loginIdentifier");
            if (identifier == null || identifier.isBlank()) {
                identifier = request.getParameter("phone");
            }
            String password = request.getParameter("password");

            // Verify credentials via service layer (supports User ID/Username or Phone)
            User user = service.login(identifier, password);
            if (user == null) {
                request.setAttribute("error", "User ID / phone or password is incorrect.");
                request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
                return;
            }

            // Authentication successful: create/retrieve HTTP Session and store user object
            HttpSession session = request.getSession(true);
            request.changeSessionId();
            session.setAttribute("user", user);

            // Handle optional "Remember me" checkbox
            if (request.getParameter("remember") != null) {
                String token = dao.createRememberToken(user.getId());
                // Issue HTTP cookie with 30 days expiration (2,592,000 seconds)
                response.addHeader(
                    "Set-Cookie",
                    "finora_remember=" + token + "; Max-Age=2592000; Path=" + cookiePath(request)
                            + "; HttpOnly; SameSite=Lax" + (request.isSecure() ? "; Secure" : "")
                );
            }

            // Redirect user to the main overview dashboard
            response.sendRedirect(request.getContextPath() + "/app/home");

        } catch (Exception exception) {
            request.setAttribute("error", "Could not sign in. Please try again.");
            request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
        }
    }

    /**
     * Clears user session, invalidates Remember Me token in database, and redirects to /login.
     */
    private void handleLogout(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        // Remove remember token from SQLite database
        Cookie remembered = findCookie(request, "finora_remember");
        if (remembered != null) {
            try {
                dao.removeRememberToken(remembered.getValue());
            } catch (Exception ignored) { }
        }

        // Invalidate HTTP Session on the server
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        // Overwrite client cookie with an expired cookie (MaxAge=0)
        Cookie clearCookie = new Cookie("finora_remember", "");
        clearCookie.setMaxAge(0);
        clearCookie.setHttpOnly(true);
        clearCookie.setPath(cookiePath(request));
        clearCookie.setSecure(request.isSecure());
        response.addCookie(clearCookie);

        // Redirect to login page
        response.sendRedirect(request.getContextPath() + "/login");
    }

    /**
     * Helper to retrieve a cookie by name.
     */
    private String cookiePath(HttpServletRequest request) {
        return request.getContextPath().isEmpty() ? "/" : request.getContextPath();
    }

    private Cookie findCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if (name.equals(c.getName())) {
                    return c;
                }
            }
        }
        return null;
    }
}
