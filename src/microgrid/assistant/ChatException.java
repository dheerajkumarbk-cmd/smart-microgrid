package microgrid.assistant;

/**
 * The language model could not answer. The message is always safe to show to the
 * user: plain English and never containing the API key.
 */
public class ChatException extends Exception {

    private static final long serialVersionUID = 1L;

    public ChatException(String friendlyMessage) {
        super(friendlyMessage);
    }
}
