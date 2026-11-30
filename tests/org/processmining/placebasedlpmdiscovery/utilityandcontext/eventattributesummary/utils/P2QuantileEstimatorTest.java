package org.processmining.placebasedlpmdiscovery.utilityandcontext.eventattributesummary.utils;

import org.junit.Assert;
import org.junit.Test;

import java.util.*;

public class P2QuantileEstimatorTest {

    private static final double[] QUARTILES = {0.25, 0.5, 0.75};

    private static P2QuantileEstimator estimatorWith(double p, double[] values) {
        P2QuantileEstimator estimator = new P2QuantileEstimator(p);
        for (double value : values) {
            estimator.add(value);
        }
        return estimator;
    }

    private static double exactQuantile(double[] values, double p) {
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        return QuartileTracker.exactQuantile(sorted, p);
    }

    private static double[] shuffledRange(int from, int to, long seed) {
        List<Double> values = new ArrayList<>();
        for (int i = from; i <= to; ++i) {
            values.add((double) i);
        }
        Collections.shuffle(values, new Random(seed));
        return values.stream().mapToDouble(Double::doubleValue).toArray();
    }

    @Test(expected = IllegalArgumentException.class)
    public void givenZeroQuantile_whenCreate_thenThrows() {
        new P2QuantileEstimator(0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void givenOneQuantile_whenCreate_thenThrows() {
        new P2QuantileEstimator(1);
    }

    @Test
    public void givenNoValues_whenGetQuantile_thenNaN() {
        P2QuantileEstimator estimator = new P2QuantileEstimator(0.5);

        Assert.assertTrue(Double.isNaN(estimator.getQuantile()));
        Assert.assertEquals(0, estimator.getCount());
    }

    @Test
    public void givenSingleValue_whenGetQuantile_thenThatValue() {
        for (double p : QUARTILES) {
            Assert.assertEquals(7.0, estimatorWith(p, new double[]{7}).getQuantile(), 0);
        }
    }

    @Test
    public void givenFewerValuesThanBufferSize_whenGetQuantile_thenExactInterpolatedQuantile() {
        // 1..10 in random order: h = 9p, so Q1 = 3 + 0.25 * (4 - 3), median = 5.5, Q3 = 7 + 0.75 * (8 - 7)
        double[] values = shuffledRange(1, 10, 1);

        Assert.assertEquals(3.25, estimatorWith(0.25, values).getQuantile(), 1e-12);
        Assert.assertEquals(5.5, estimatorWith(0.5, values).getQuantile(), 1e-12);
        Assert.assertEquals(7.75, estimatorWith(0.75, values).getQuantile(), 1e-12);
    }

    @Test
    public void givenOneValueLessThanBufferSize_whenGetQuantile_thenStillExact() {
        double[] values = shuffledRange(1, 31, 2);

        for (double p : QUARTILES) {
            Assert.assertEquals(exactQuantile(values, p), estimatorWith(p, values).getQuantile(), 1e-12);
        }
    }

    @Test
    public void givenExactlyBufferSizeValues_whenGetQuantile_thenMarkerIsOnClosestRank() {
        // the markers are initialized on the observations at the rounded desired ranks, so the estimate may be off
        // from the interpolated exact quantile by at most one rank (here: a difference of 1)
        double[] values = shuffledRange(1, 32, 3);

        for (double p : QUARTILES) {
            Assert.assertEquals(exactQuantile(values, p), estimatorWith(p, values).getQuantile(), 1.0);
        }
    }

    @Test
    public void givenValues_whenAdd_thenCountIncreases() {
        P2QuantileEstimator estimator = new P2QuantileEstimator(0.5);
        for (int i = 1; i <= 100; ++i) {
            estimator.add(i);
            Assert.assertEquals(i, estimator.getCount());
        }
    }

    @Test
    public void givenConstantValues_whenGetQuantile_thenThatConstant() {
        double[] values = new double[1000];
        Arrays.fill(values, 5.0);

        for (double p : QUARTILES) {
            Assert.assertEquals(5.0, estimatorWith(p, values).getQuantile(), 0);
        }
    }

    @Test
    public void givenManyUniformValues_whenGetQuantile_thenCloseToTrueQuantile() {
        Random random = new Random(42);
        double[] values = new double[100_000];
        for (int i = 0; i < values.length; ++i) {
            values[i] = random.nextDouble();
        }

        for (double p : QUARTILES) {
            double estimate = estimatorWith(p, values).getQuantile();
            Assert.assertEquals("p = " + p, p, estimate, 0.01);
            Assert.assertEquals("p = " + p, exactQuantile(values, p), estimate, 0.01);
        }
    }

    @Test
    public void givenManyNormalValues_whenGetQuantile_thenCloseToExactQuantile() {
        Random random = new Random(7);
        double[] values = new double[50_000];
        for (int i = 0; i < values.length; ++i) {
            values[i] = 100 + 15 * random.nextGaussian();
        }

        // within 5% of the standard deviation
        for (double p : QUARTILES) {
            Assert.assertEquals("p = " + p, exactQuantile(values, p), estimatorWith(p, values).getQuantile(), 0.75);
        }
    }

    @Test
    public void givenSkewedValues_whenGetQuantile_thenCloseToExactQuantile() {
        // exponential distribution, e.g. durations: the quartiles are far from the middle of the range
        Random random = new Random(11);
        double[] values = new double[50_000];
        for (int i = 0; i < values.length; ++i) {
            values[i] = -Math.log(1 - random.nextDouble());
        }

        for (double p : QUARTILES) {
            Assert.assertEquals("p = " + p, exactQuantile(values, p), estimatorWith(p, values).getQuantile(), 0.03);
        }
    }

    @Test
    public void givenAscendingValues_whenGetQuantile_thenCloseToExactQuantile() {
        // sorted input, e.g. timestamps, keeps pushing every new value beyond the maximum marker
        double[] values = new double[10_000];
        for (int i = 0; i < values.length; ++i) {
            values[i] = i;
        }

        for (double p : QUARTILES) {
            Assert.assertEquals("p = " + p, exactQuantile(values, p), estimatorWith(p, values).getQuantile(),
                    0.01 * values.length);
        }
    }

    @Test
    public void givenDescendingValues_whenGetQuantile_thenCloseToExactQuantile() {
        double[] values = new double[10_000];
        for (int i = 0; i < values.length; ++i) {
            values[i] = values.length - i;
        }

        for (double p : QUARTILES) {
            Assert.assertEquals("p = " + p, exactQuantile(values, p), estimatorWith(p, values).getQuantile(),
                    0.01 * values.length);
        }
    }

    @Test
    public void givenFewDistinctValues_whenGetQuantile_thenWithinRangeAndOrdered() {
        Random random = new Random(5);
        double[] values = new double[10_000];
        for (int i = 0; i < values.length; ++i) {
            values[i] = 1 + random.nextInt(3);
        }

        double q1 = estimatorWith(0.25, values).getQuantile();
        double median = estimatorWith(0.5, values).getQuantile();
        double q3 = estimatorWith(0.75, values).getQuantile();

        Assert.assertTrue(1 <= q1 && q1 <= median && median <= q3 && q3 <= 3);
        Assert.assertEquals(exactQuantile(values, 0.5), median, 0.5);
    }

    @Test
    public void givenRandomStream_whenAddingValues_thenEstimateAlwaysWithinObservedRange() {
        Random random = new Random(3);
        for (double p : QUARTILES) {
            P2QuantileEstimator estimator = new P2QuantileEstimator(p);
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < 5_000; ++i) {
                double value = random.nextGaussian() * (i % 100 == 0 ? 100 : 1); // occasional outliers
                min = Math.min(min, value);
                max = Math.max(max, value);
                estimator.add(value);

                double estimate = estimator.getQuantile();
                Assert.assertFalse(Double.isNaN(estimate));
                Assert.assertTrue("p = " + p + ", i = " + i, min <= estimate && estimate <= max);
            }
        }
    }
}
