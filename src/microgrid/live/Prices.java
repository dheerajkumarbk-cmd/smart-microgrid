package microgrid.live;

/**
 * Energy prices (immutable record).
 *
 * @param dieselRsPerLitre   price of one litre of diesel, Rupees
 * @param kwhPerLitre        electricity a small generator makes from one litre, kWh
 * @param gridTariffRsPerKwh government grid price, Rupees per kWh (for comparison)
 * @param asOf               date the values were checked
 * @param note               where the values come from
 */
public record Prices(double dieselRsPerLitre, double kwhPerLitre, double gridTariffRsPerKwh,
                     String asOf, String note) {

    /** Fuel cost of one kWh from the diesel generator = price per litre / kWh per litre. */
    public double dieselRsPerKwh() {
        return dieselRsPerLitre / kwhPerLitre;
    }
}
