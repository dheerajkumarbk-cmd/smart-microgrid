package microgrid.assistant;

import java.util.List;

/**
 * INTERFACE for any large language model (LLM) that can continue a conversation.
 * The assistant only depends on this interface, so Gemini could be replaced by
 * another provider (or a fake model in a test) without changing the handler.
 */
public interface ChatModel {

    /** Name of the model that answers, e.g. "gemini-2.5-flash". */
    String modelName();

    /**
     * Asks the model for the next reply.
     *
     * @param systemInstruction the rules and the grid facts the model must use
     * @param conversation      earlier turns plus the new user question (last)
     * @return the model's answer as plain text
     * @throws ChatException with a friendly message when the model cannot answer
     */
    String reply(String systemInstruction, List<ChatTurn> conversation) throws ChatException;
}
