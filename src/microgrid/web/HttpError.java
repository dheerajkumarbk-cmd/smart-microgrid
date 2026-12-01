package microgrid.web;

/**
 * An error that already knows its HTTP status code, e.g. 401 "Please sign in"
 * or 405 "Method not allowed". The Router turns it into {"error": "..."}.
 */
public class HttpError extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;

    public HttpError(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
