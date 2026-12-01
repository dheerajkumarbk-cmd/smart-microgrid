package microgrid.core;

/**
 * How important a building is. When there is not enough power,
 * CRITICAL buildings are served first and LOW buildings are cut first.
 * (Enum order matters: CRITICAL comes first when sorting.)
 */
public enum Priority {
    CRITICAL(1, "Critical"),
    HIGH(2, "High"),
    MEDIUM(3, "Medium"),
    LOW(4, "Low");

    private final int rank;
    private final String label;

    Priority(int rank, String label) {
        this.rank = rank;
        this.label = label;
    }

    public int getRank()     { return rank; }
    public String getLabel() { return label; }
}
