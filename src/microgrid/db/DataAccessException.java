package microgrid.db;

/**
 * Thrown by the repositories when the database fails.
 * It wraps the CHECKED SQLException into an UNCHECKED exception, so the rest of the
 * program does not have to write "throws SQLException" everywhere. The web layer
 * turns it into an HTTP 500 response.
 */
public class DataAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String whatFailed, Throwable cause) {
        super(whatFailed + ": " + cause.getMessage(), cause);
    }
}
