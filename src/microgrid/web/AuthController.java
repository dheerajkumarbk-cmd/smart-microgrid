package microgrid.web;

import microgrid.auth.AuthService;
import microgrid.core.JsonBuilder;
import microgrid.core.JsonFields;

/**
 * API for signing in and out.
 *
 * The session token is sent in a cookie with these flags:
 *  - HttpOnly : JavaScript in the page cannot read it, so an injected script cannot steal it
 *  - SameSite=Lax : the browser does not send it with requests started by other websites
 *  - Max-Age  : the browser forgets it after 8 hours (the server also checks expires_at)
 */
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    public void registerRoutes(Router router) {
        router.post("/api/auth/login", req -> {
            JsonFields body = req.jsonBody();
            return auth.login(body.optionalText("username"), body.optionalText("password"))
                    .map(login -> Response.ok(userJson(login.user().toJson()))
                            .withHeader("Set-Cookie", cookie(login.token(), AuthService.SESSION_HOURS * 3600)))
                    .orElseGet(() -> Response.error(401, "Wrong username or password"));
        });
        router.post("/api/auth/logout", req -> {
            auth.logout(req.cookie(AuthFilter.SESSION_COOKIE));
            return Response.okTrue().withHeader("Set-Cookie", cookie("", 0));   // Max-Age=0 deletes it
        });
        router.get("/api/auth/me", req -> Response.ok(userJson(req.user().toJson())));
    }

    private static String userJson(String user) {
        return new JsonBuilder().addRaw("user", user).build();
    }

    private static String cookie(String value, int maxAgeSeconds) {
        return AuthFilter.SESSION_COOKIE + "=" + value + "; Path=/; HttpOnly; SameSite=Lax; Max-Age=" + maxAgeSeconds;
    }
}
