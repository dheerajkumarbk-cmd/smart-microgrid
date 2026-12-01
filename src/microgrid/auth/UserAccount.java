package microgrid.auth;

/**
 * One row of the "users" table: the user plus the stored password hash and salt.
 * Only the login code needs this; everything else uses the plain User.
 */
public record UserAccount(User user, String passwordHash, String passwordSalt) { }
