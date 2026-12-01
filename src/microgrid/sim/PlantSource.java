package microgrid.sim;

import microgrid.sources.PowerSource;

/**
 * One source inside a simulated plant, tagged with its kind so the simulator can
 * check whether it is broken at a given hour.
 */
public record PlantSource(Equipment kind, PowerSource source) { }
