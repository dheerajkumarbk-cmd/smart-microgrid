package microgrid.grid;

/** CUSTOM EXCEPTION: thrown when the user asks for a building number that does not exist. */
public class BuildingNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BuildingNotFoundException(int id) {
        super("There is no building with number " + id + ".");
    }
}
