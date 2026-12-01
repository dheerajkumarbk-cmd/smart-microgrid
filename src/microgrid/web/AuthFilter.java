package microgrid.web;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;

import microgrid.auth.AuthService;
import microgrid.auth.User;
import microgrid.core.Json;

/**
 * The ONE place where sign-in is checked (a "guard").
 *
 * The web server puts this FILTER in front of every /api/... handler, including the
 * AI, live, simulation-lab and assistant modules. A request without a valid session
 * cookie never reaches them: it gets 401 {"error": "Please sign in"} instead.
 * Only signing in (and out) is allowed without a session. Static files stay public.
 */
public class AuthFilter extends Filter {

    public static final String SESSION_COOKIE = "mg_session";
    static final String USER_ATTRIBUTE = "microgrid.user";

    private static final Set<String> PUBLIC_PATHS = Set.of("/api/auth/login", "/api/auth/logout");

    private final AuthService auth;

    public AuthFilter(AuthService auth) {
        this.auth = auth;
    }

    @Override
    public void doFilter(HttpExchange ex, Chain chain) throws IOException {
        if (PUBLIC_PATHS.contains(ex.getRequestURI().getPath())) {
            chain.doFilter(ex);
            return;
        }
        Optional<User> user;
        try {
            user = auth.currentUser(HttpIo.cookie(ex, SESSION_COOKIE));
        } catch (RuntimeException e) {
            HttpIo.sendJson(ex, 500, Json.error("Could not check the sign-in: " + e.getMessage()));
            return;
        }
        if (user.isEmpty()) {
            HttpIo.sendJson(ex, 401, Json.error("Please sign in"));
            return;
        }
        ex.setAttribute(USER_ATTRIBUTE, user.get());   // handlers can ask who is signed in
        chain.doFilter(ex);
    }

    @Override
    public String description() {
        return "Allows /api requests only with a valid session cookie";
    }
}
