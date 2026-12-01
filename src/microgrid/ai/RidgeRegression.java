package microgrid.ai;

import java.util.List;

/**
 * RIDGE REGRESSION: a linear model   prediction = w0*x0 + w1*x1 + ... + wn*xn
 *
 * HOW IT LEARNS THE WEIGHTS w (closed form, no trial and error):
 *   Put all training inputs in a table X (one row per hour, one column per feature)
 *   and all right answers in a column y. The best weights solve
 *
 *        (X^T X + lambda * I) w = X^T y        ("normal equations")
 *
 *   - X^T X and X^T y come from "make the squared errors as small as possible".
 *   - lambda * I is the RIDGE part: it adds a small cost for big weights, so the
 *     model stays smooth and does not chase the random noise in the data
 *     (this is called regularisation; it prevents "overfitting").
 *   We solve these equations with Gaussian elimination (see LinearSystem).
 *
 * STANDARDISATION: features have very different sizes, so before learning each
 * feature column is changed to   (value - mean) / standardDeviation.
 * Then every column has mean 0 and spread 1, and lambda treats them all fairly.
 *
 * RULE: feature 0 must be the BIAS (always 1). It is not standardised and not
 * punished by lambda, because it only says "the average level".
 */
public final class RidgeRegression implements RegressionModel {

    private final double lambda;
    private double[] means;
    private double[] scales;
    private double[] weights;

    /** @param lambda how strongly big weights are punished (0 = plain least squares) */
    public RidgeRegression(double lambda) {
        if (lambda < 0) throw new IllegalArgumentException("lambda cannot be negative");
        this.lambda = lambda;
    }

    @Override
    public void fit(List<Sample> samples) {
        if (samples.isEmpty()) throw new IllegalArgumentException("No training samples");
        int d = samples.get(0).features().length;
        double[][] x = new double[samples.size()][];
        for (int i = 0; i < x.length; i++) x[i] = samples.get(i).features();
        learnScaling(x, d);

        // Build A = X^T X + lambda*I   and   b = X^T y   (on standardised features)
        double[][] a = new double[d][d];
        double[] b = new double[d];
        for (int i = 0; i < x.length; i++) {
            double[] z = standardise(x[i]);
            double y = samples.get(i).target();
            for (int r = 0; r < d; r++) {
                b[r] += z[r] * y;
                for (int c = 0; c < d; c++) a[r][c] += z[r] * z[c];
            }
        }
        for (int j = 1; j < d; j++) a[j][j] += lambda; // j = 0 is the bias: not punished

        weights = LinearSystem.solve(a, b);
    }

    @Override
    public double predict(double[] features) {
        if (weights == null) throw new IllegalStateException("Call fit() before predict()");
        double[] z = standardise(features);
        double sum = 0;
        for (int j = 0; j < z.length; j++) sum += weights[j] * z[j];
        return sum;
    }

    /** Remembers each column's mean and standard deviation from the training data. */
    private void learnScaling(double[][] x, int d) {
        means = new double[d];
        scales = new double[d];
        scales[0] = 1; // the bias stays exactly 1
        for (int j = 1; j < d; j++) {
            double mean = 0;
            for (double[] row : x) mean += row[j];
            mean /= x.length;
            double variance = 0;
            for (double[] row : x) variance += (row[j] - mean) * (row[j] - mean);
            double std = Math.sqrt(variance / x.length);
            means[j] = mean;
            scales[j] = std > 1e-9 ? std : 1; // a column that never changes: avoid dividing by 0
        }
    }

    private double[] standardise(double[] row) {
        double[] z = new double[row.length];
        for (int j = 0; j < row.length; j++) z[j] = (row[j] - means[j]) / scales[j];
        return z;
    }
}
