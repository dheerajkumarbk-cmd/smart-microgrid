package microgrid.ai;

/**
 * One training example: the inputs (features) and the right answer (target).
 * Example: features of "19:00, sunny" and target "138 kW of demand".
 */
public record Sample(double[] features, double target) {

    public Sample {
        features = features.clone(); // keep our own copy, so the sample can never change
    }

    @Override
    public double[] features() {
        return features.clone();
    }
}
