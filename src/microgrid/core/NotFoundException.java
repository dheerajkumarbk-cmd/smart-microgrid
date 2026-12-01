package microgrid.core;

/**
 * A CUSTOM EXCEPTION: thrown when something the user asked for does not exist
 * (for example a building id that is not in the database).
 * The web layer turns it into an HTTP 404 response.
 */
public class NotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(message);
    }
}
