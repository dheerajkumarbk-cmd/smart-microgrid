package microgrid.db;

/** MODEL class: one row of the "hourly_readings" table (what happened in one simulated hour). */
public record HourlyReading(int day, int hour, String weather, double demandKw, double suppliedKw,
                            double renewableKw, double costRs, double co2Kg, double batteryPercent) { }
