package microgrid.db;

import java.util.Optional;

import microgrid.auth.UserAccount;

/** REPOSITORY for the "users" table. */
public interface UserRepository {

    Optional<UserAccount> findByUsername(String username);

    /** Saves a new user (the password must already be hashed). */
    void insert(String username, String displayName, String role, String passwordHash, String passwordSalt);
}
