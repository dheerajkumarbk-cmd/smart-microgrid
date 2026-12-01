package microgrid.auth;

import microgrid.core.JsonBuilder;

/** A signed-in person, as the rest of the program sees them (no password data here). */
public record User(int id, String username, String displayName, String role) {

    public String toJson() {
        return new JsonBuilder()
                .add("username", username)
                .add("displayName", displayName)
                .add("role", role)
                .build();
    }
}
