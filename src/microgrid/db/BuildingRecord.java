package microgrid.db;

import java.time.LocalDateTime;

import microgrid.loads.Load;
import microgrid.loads.LoadCreator;

/**
 * MODEL class: one row of the "buildings" table, exactly as it is stored.
 *
 * It is kept separate from the simulation's Load objects on purpose:
 * a BuildingRecord knows WHERE a building is and WHEN it was created (data),
 * a Load knows HOW MUCH power it needs each hour (behaviour).
 * toLoad() turns the stored data into a living simulation object.
 *
 * @param id        primary key (0 for a building that is not saved yet)
 * @param connected false when the operator has switched the building off
 */
public record BuildingRecord(int id, String name, String type, int x, int y, int w, int h,
                             double ratedKw, String notes, boolean connected,
                             LocalDateTime createdAt, LocalDateTime updatedAt) {

    /** A new building that is not in the database yet (no id and no timestamps). */
    public static BuildingRecord unsaved(String name, String type, int x, int y, int w, int h,
                                         double ratedKw, String notes) {
        return new BuildingRecord(0, name, type, x, y, w, h, ratedKw, notes, true, null, null);
    }

    /** A copy with new editable values (name, position, power, notes). */
    public BuildingRecord withChanges(String newName, int newX, int newY, double newRatedKw, String newNotes) {
        return new BuildingRecord(id, newName, type, newX, newY, w, h, newRatedKw, newNotes,
                connected, createdAt, updatedAt);
    }

    /** FACTORY PATTERN in use: the right Load subclass is chosen from the type name. */
    public Load toLoad() {
        Load load = LoadCreator.create(type, id, name, ratedKw);
        if (!connected) load.turnOff();
        return load;
    }
}
