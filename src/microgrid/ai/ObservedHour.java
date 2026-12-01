package microgrid.ai;

import microgrid.core.Weather;

/** One real hour the grid has already lived through: when, what weather, and the demand measured. */
public record ObservedHour(int hour, Weather weather, double demandKw) { }
