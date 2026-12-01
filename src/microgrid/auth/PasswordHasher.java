package microgrid.auth;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Turns a password into a HASH that is safe to store.
 *
 * HASHING vs ENCRYPTION: encryption can be reversed with a key; a hash cannot be
 * reversed at all. We never need the password back - at login we simply hash what
 * the user typed and compare the two hashes.
 *
 * SALT: 16 random bytes stored next to each hash. Two users with the same password
 * get different hashes, and ready-made tables of hashed common passwords are useless.
 *
 * PBKDF2 repeats the hash 120,000 times on purpose, so guessing millions of
 * passwords from a stolen database would take a very long time.
 */
public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120_000;
    private static final int HASH_BITS = 256;
    private static final int SALT_BYTES = 16;

    private final SecureRandom random = new SecureRandom();   // unpredictable, unlike java.util.Random

    /** A new random salt, as Base64 text. */
    public String newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /** The Base64 hash of a password with the given salt. */
    public String hash(String password, String salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), Base64.getDecoder().decode(salt),
                ITERATIONS, HASH_BITS);
        try {
            byte[] hash = SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 is not available in this Java", e);
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * CONSTANT-TIME comparison: MessageDigest.isEqual always looks at every byte,
     * so an attacker cannot learn how many bytes matched by measuring the time.
     */
    public boolean matches(String password, String salt, String expectedHash) {
        byte[] actual = Base64.getDecoder().decode(hash(password, salt));
        byte[] expected = Base64.getDecoder().decode(expectedHash);
        return MessageDigest.isEqual(actual, expected);
    }
}
