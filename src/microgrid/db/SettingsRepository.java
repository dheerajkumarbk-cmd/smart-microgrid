package microgrid.db;

import java.util.Optional;

/** REPOSITORY for the simple key/value "settings" table. */
public interface SettingsRepository {

    Optional<String> get(String key);

    /** Inserts the setting, or replaces its value if the key already exists. */
    void put(String key, String value);
}
