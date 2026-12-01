package microgrid.db;

import java.util.List;
import java.util.Optional;

/**
 * REPOSITORY (DAO) PATTERN: an INTERFACE that lists what we can do with buildings
 * in storage, without saying HOW it is stored.
 *
 * The rest of the program only uses this interface. JdbcBuildingRepository is one
 * implementation using SQL; a test could use an in-memory one instead.
 * The SQL stays in one class, and the business logic never sees SQL.
 */
public interface BuildingRepository {

    List<BuildingRecord> findAll();

    Optional<BuildingRecord> findById(int id);

    Optional<BuildingRecord> findByName(String name);

    /** Saves a new building and returns it with its generated id and timestamps. */
    BuildingRecord insert(BuildingRecord building);

    /** Saves all buildings together in ONE transaction (all or nothing). */
    void insertAll(List<BuildingRecord> buildings);

    /** Saves the editable values (name, position, power, notes) and returns the stored row. */
    BuildingRecord update(BuildingRecord building);

    void setConnected(int id, boolean connected);

    /** @return true if a row was deleted */
    boolean delete(int id);

    int count();

    /** Buildings grouped by priority (a JOIN + GROUP BY query). */
    List<PrioritySummary> summaryByPriority();
}
