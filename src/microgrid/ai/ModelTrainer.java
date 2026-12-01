package microgrid.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Trains the demand, solar and wind models and measures how good they are.
 *
 * HOLD-OUT TEST: we hide 20% of the hours, train on the other 80%, and check the
 * predictions on the hidden hours. The average size of the mistakes is the
 * MAE (Mean Absolute Error) in kW. Testing on unseen hours is honest: a model
 * could simply memorise the hours it trained on.
 * After the test, the final model is trained again on ALL the data.
 */
final class ModelTrainer {

    static final double LAMBDA = 1.0;
    private static final double TEST_SHARE = 0.2;
    private static final long SHUFFLE_SEED = 7;

    private final FeatureBuilder demandFeatures = FeatureBuilder.forDemand();
    private final FeatureBuilder solarFeatures = FeatureBuilder.forSolar();
    private final FeatureBuilder windFeatures = FeatureBuilder.forWind();

    TrainedModels train(GridSnapshot grid, List<ObservedHour> observed) {
        TrainingSet data = TrainingSet.create(grid, observed, demandFeatures, solarFeatures, windFeatures);
        return new TrainedModels(
                fitAll(data.demand()), fitAll(data.solar()), fitAll(data.wind()),
                demandFeatures, solarFeatures, windFeatures,
                holdOutMae(data.demand()), holdOutMae(data.solar()), holdOutMae(data.wind()),
                data.demand().size(), LAMBDA);
    }

    private static RegressionModel fitAll(List<Sample> samples) {
        RegressionModel model = new RidgeRegression(LAMBDA);
        model.fit(samples);
        return model;
    }

    /** Train on a random 80%, return the mean absolute error on the other 20%. */
    private static double holdOutMae(List<Sample> samples) {
        List<Sample> shuffled = new ArrayList<>(samples);
        Collections.shuffle(shuffled, new Random(SHUFFLE_SEED));
        int testCount = (int) Math.round(shuffled.size() * TEST_SHARE);
        List<Sample> test = shuffled.subList(0, testCount);
        List<Sample> train = shuffled.subList(testCount, shuffled.size());

        RegressionModel model = fitAll(train);
        double totalError = 0;
        for (Sample s : test) {
            double guess = Math.max(0, model.predict(s.features()));
            totalError += Math.abs(guess - s.target());
        }
        return test.isEmpty() ? 0 : totalError / test.size();
    }
}
