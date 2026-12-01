package microgrid.village;

import java.util.ArrayList;
import java.util.List;

import microgrid.core.NotFoundException;
import microgrid.db.BuildingRecord;
import microgrid.db.BuildingRepository;
import microgrid.grid.Microgrid;
import microgrid.loads.BuildingType;
import microgrid.loads.LoadCreator;
import microgrid.notify.Notifier;

/**
 * SERVICE layer for buildings: the rules for adding, editing, removing and switching.
 *
 * Every change follows the same order:
 *   1. validate the input            (PlacementValidator, unique name)
 *   2. save it in the database       (BuildingRepository)
 *   3. update the live simulation    (Microgrid recalculates the current hour)
 *   4. tell the operator             (Notifier)
 * The methods are synchronized so two users cannot place buildings on the same tile at once.
 */
public class BuildingService {

    private final BuildingRepository repository;
    private final Microgrid grid;
    private final PlacementValidator validator;
    private final Notifier notifier;

    public BuildingService(BuildingRepository repository, Microgrid grid,
                           PlacementValidator validator, Notifier notifier) {
        this.repository = repository;
        this.grid = grid;
        this.validator = validator;
        this.notifier = notifier;
    }

    public List<BuildingRecord> all() {
        return repository.findAll();
    }

    public BuildingRecord get(int id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("There is no building with id " + id + "."));
    }

    public synchronized BuildingRecord add(NewBuilding request) {
        BuildingType type = LoadCreator.find(request.type())
                .orElseThrow(() -> new IllegalArgumentException(LoadCreator.unknownTypeMessage(request.type())));
        String name = validator.checkName(request.name());
        checkNameIsFree(name, 0);
        double ratedKw = request.ratedKw() == null ? type.defaultRatedKw() : request.ratedKw();
        validator.checkRatedKw(ratedKw);
        Rect area = new Rect(request.x(), request.y(), type.width(), type.height());
        validator.checkArea(area, repository.findAll(), 0);

        BuildingRecord saved = repository.insert(BuildingRecord.unsaved(name, type.type(),
                area.x(), area.y(), area.w(), area.h(), ratedKw, validator.checkNotes(request.notes())));
        grid.addLoad(saved.toLoad());
        notifier.notify(Notifier.Level.INFO, "Building added",
                String.format("%s (%s, %.0f kW, %s priority) was added at tile (%d, %d).",
                        saved.name(), saved.type(), saved.ratedKw(), type.priority().getLabel(),
                        saved.x(), saved.y()),
                grid.getHour());
        return saved;
    }

    public synchronized BuildingRecord update(int id, BuildingChanges changes) {
        BuildingRecord old = get(id);
        String name = changes.name() == null ? old.name() : validator.checkName(changes.name());
        if (!name.equalsIgnoreCase(old.name())) checkNameIsFree(name, id);
        double ratedKw = changes.ratedKw() == null ? old.ratedKw() : changes.ratedKw();
        validator.checkRatedKw(ratedKw);
        int x = changes.x() == null ? old.x() : changes.x();
        int y = changes.y() == null ? old.y() : changes.y();
        validator.checkArea(new Rect(x, y, old.w(), old.h()), repository.findAll(), id);
        String notes = changes.notes() == null ? old.notes() : validator.checkNotes(changes.notes());

        BuildingRecord saved = repository.update(old.withChanges(name, x, y, ratedKw, notes));
        grid.replaceLoad(saved.toLoad());
        notifier.notify(Notifier.Level.INFO, "Building edited", describeChanges(old, saved), grid.getHour());
        return saved;
    }

    public synchronized void delete(int id) {
        BuildingRecord old = get(id);
        if (!repository.delete(id)) throw new NotFoundException("There is no building with id " + id + ".");
        grid.removeLoad(id);
        notifier.notify(Notifier.Level.INFO, "Building removed",
                old.name() + " (" + old.type() + ") was removed from the map.", grid.getHour());
    }

    /** Connects a disconnected building, or disconnects a connected one. */
    public synchronized BuildingRecord toggle(int id) {
        BuildingRecord old = get(id);
        boolean connected = !old.connected();
        repository.setConnected(id, connected);
        grid.setLoadConnected(id, connected);
        notifier.notify(Notifier.Level.INFO, connected ? "Building reconnected" : "Building disconnected",
                old.name() + (connected ? " was connected to the grid again." : " was disconnected by the operator."),
                grid.getHour());
        return get(id);
    }

    public synchronized BuildingRecord toggleByName(String name) {
        BuildingRecord b = repository.findByName(name == null ? "" : name.trim())
                .orElseThrow(() -> new NotFoundException("There is no building named '" + name + "'."));
        return toggle(b.id());
    }

    private void checkNameIsFree(String name, int ownId) {
        repository.findByName(name).ifPresent(existing -> {
            if (existing.id() != ownId) {
                throw new IllegalArgumentException("A building named '" + name + "' already exists. "
                        + "Please choose another name.");
            }
        });
    }

    private static String describeChanges(BuildingRecord before, BuildingRecord after) {
        List<String> parts = new ArrayList<>();
        if (!before.name().equals(after.name())) parts.add("renamed from " + before.name());
        if (before.ratedKw() != after.ratedKw()) {
            parts.add(String.format("rated power %.0f kW -> %.0f kW", before.ratedKw(), after.ratedKw()));
        }
        if (before.x() != after.x() || before.y() != after.y()) {
            parts.add(String.format("moved to tile (%d, %d)", after.x(), after.y()));
        }
        if (!String.valueOf(before.notes()).equals(String.valueOf(after.notes()))) parts.add("notes changed");
        String what = parts.isEmpty() ? "saved with no changes" : String.join(", ", parts);
        return after.name() + ": " + what + ".";
    }
}
