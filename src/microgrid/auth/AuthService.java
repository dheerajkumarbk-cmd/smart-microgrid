package microgrid.auth;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

import microgrid.db.SessionRepository;
import microgrid.db.UserRepository;

/**
 * Sign-in logic: checks passwords and manages sessions.
 *
 * A SESSION is how the server remembers "this browser has signed in".
 * After a correct password we create a long random token, store it in the
 * sessions table and give it to the browser in a cookie. Every later request
 * sends the cookie back, and we look the token up again.
 */
public class AuthService {

    public static final int SESSION_HOURS = 8;
    private static final int TOKEN_BYTES = 32;   // 256 random bits: impossible to guess

    private static final String DEMO_USERNAME = "operator";
    private static final String DEMO_PASSWORD = "microgrid123";

    /** What a successful login returns: the new session token and who signed in. */
    public record Login(String token, User user) { }

    private final UserRepository users;
    private final SessionRepository sessions;
    private final PasswordHasher hasher;
    private final SecureRandom random = new SecureRandom();

    /** Hash of a throw-away password, used so a wrong username takes as long as a wrong password. */
    private final String dummySalt;
    private final String dummyHash;

    public AuthService(UserRepository users, SessionRepository sessions, PasswordHasher hasher) {
        this.users = users;
        this.sessions = sessions;
        this.hasher = hasher;
        this.dummySalt = hasher.newSalt();
        this.dummyHash = hasher.hash("not-a-real-password", dummySalt);
    }

    /** Creates the demo account (operator / microgrid123) the first time the program runs. */
    public void createDemoAccountIfMissing() {
        if (users.findByUsername(DEMO_USERNAME).isPresent()) return;
        String salt = hasher.newSalt();
        users.insert(DEMO_USERNAME, "Duty Operator", "Operator", hasher.hash(DEMO_PASSWORD, salt), salt);
    }

    /** @return a new session when the username and password are right, otherwise empty */
    public Optional<Login> login(String username, String password) {
        if (username == null || password == null) return Optional.empty();
        Optional<UserAccount> account = users.findByUsername(username.trim());
        if (account.isEmpty()) {
            hasher.matches(password, dummySalt, dummyHash);   // same work, so timing does not reveal valid names
            return Optional.empty();
        }
        UserAccount a = account.get();
        if (!hasher.matches(password, a.passwordSalt(), a.passwordHash())) return Optional.empty();

        LocalDateTime now = LocalDateTime.now();
        sessions.deleteExpired(now);                           // small clean-up on every login
        String token = newToken();
        sessions.create(token, a.user().id(), now.plusHours(SESSION_HOURS));
        return Optional.of(new Login(token, a.user()));
    }

    /** The user who owns this session token, if the session is still valid. */
    public Optional<User> currentUser(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        return sessions.findUser(token, LocalDateTime.now());
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) sessions.delete(token);
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);   // 64 hexadecimal characters
    }
}
