package microgrid.db;

import java.time.LocalDateTime;
import java.util.Optional;

import microgrid.auth.User;

/** REPOSITORY for the "sessions" table (who is signed in from which browser). */
public interface SessionRepository {

    void create(String token, int userId, LocalDateTime expiresAt);

    /** The user of a session that has not expired yet (a JOIN of sessions and users). */
    Optional<User> findUser(String token, LocalDateTime now);

    void delete(String token);

    /** Removes all sessions that ended before "now". */
    void deleteExpired(LocalDateTime now);
}
