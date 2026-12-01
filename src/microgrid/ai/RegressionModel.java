package microgrid.ai;

import java.util.List;

/**
 * INTERFACE: a machine-learning model that predicts a NUMBER (that is "regression").
 *   fit()     = learn from examples
 *   predict() = guess the number for new inputs
 * RidgeRegression is our implementation; another model could replace it
 * without changing the code that uses this interface.
 */
public interface RegressionModel {

    /** Learns from the samples. All samples must have the same number of features. */
    void fit(List<Sample> samples);

    /** Predicted target for these features. Only call after fit(). */
    double predict(double[] features);
}
