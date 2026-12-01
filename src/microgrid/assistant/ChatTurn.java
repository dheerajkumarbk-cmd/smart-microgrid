package microgrid.assistant;

/**
 * One message of a conversation (an immutable value object).
 *
 * @param role who said it: the USER or the MODEL (the assistant)
 */
public record ChatTurn(Role role, String text) {

    public enum Role { USER, MODEL }

    public ChatTurn {
        if (role == null || text == null) throw new IllegalArgumentException("A chat turn needs a role and text");
    }
}
