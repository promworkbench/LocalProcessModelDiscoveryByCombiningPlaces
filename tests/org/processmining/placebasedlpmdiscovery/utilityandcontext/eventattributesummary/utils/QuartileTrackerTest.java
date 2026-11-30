package org.processmining.placebasedlpmdiscovery.utilityandcontext.eventattributesummary.utils;

import org.junit.Assert;
import org.junit.Test;
import org.processmining.placebasedlpmdiscovery.utilityandcontext.eventattributesummary.AttributeSummary;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class QuartileTrackerTest {

    @Test
    public void givenNoValues_whenExactQuantile_thenNaN() {
        Assert.assertTrue(Double.isNaN(QuartileTracker.exactQuantile(new double[0], 0.5)));
    }

    @Test
    public void givenSingleValue_whenExactQuantile_thenThatValue() {
        double[] sorted = {4};

        Assert.assertEquals(4, QuartileTracker.exactQuantile(sorted, 0.25), 0);
        Assert.assertEquals(4, QuartileTracker.exactQuantile(sorted, 0.5), 0);
        Assert.assertEquals(4, QuartileTracker.exactQuantile(sorted, 0.75), 0);
    }

    @Test
    public void givenEvenNumberOfValues_whenExactQuantile_thenInterpolatedBetweenClosestRanks() {
        // h = 3p: 0.75 -> 1 + 0.75 * (2 - 1), 1.5 -> 2 + 0.5 * (3 - 2), 2.25 -> 3 + 0.25 * (4 - 3)
        double[] sorted = {1, 2, 3, 4};

        Assert.assertEquals(1.75, QuartileTracker.exactQuantile(sorted, 0.25), 1e-12);
        Assert.assertEquals(2.5, QuartileTracker.exactQuantile(sorted, 0.5), 1e-12);
        Assert.assertEquals(3.25, QuartileTracker.exactQuantile(sorted, 0.75), 1e-12);
    }

    @Test
    public void givenOddNumberOfValues_whenExactMedian_thenMiddleValue() {
        double[] sorted = {1, 2, 10, 20, 100};

        Assert.assertEquals(10, QuartileTracker.exactQuantile(sorted, 0.5), 0);
        Assert.assertEquals(2, QuartileTracker.exactQuantile(sorted, 0.25), 0);
        Assert.assertEquals(20, QuartileTracker.exactQuantile(sorted, 0.75), 0);
    }

    @Test
    public void givenExtremeQuantiles_whenExactQuantile_thenMinimumAndMaximum() {
        double[] sorted = {-3, 0, 8, 9};

        Assert.assertEquals(-3, QuartileTracker.exactQuantile(sorted, 0), 0);
        Assert.assertEquals(9, QuartileTracker.exactQuantile(sorted, 1), 0);
    }

    @Test
    public void givenValues_whenAdd_thenQuartileFeaturesAreWrittenAfterEveryValue() {
        QuartileTracker tracker = new QuartileTracker();
        Map<String, Number> features = new HashMap<>();
        features.put(AttributeSummary.MEAN, 42.0);

        tracker.add(3, features);
        Assert.assertEquals(3.0, features.get(AttributeSummary.Q1).doubleValue(), 0);
        Assert.assertEquals(3.0, features.get(AttributeSummary.MEDIAN).doubleValue(), 0);
        Assert.assertEquals(3.0, features.get(AttributeSummary.Q3).doubleValue(), 0);

        tracker.add(1, features);
        tracker.add(2, features);
        tracker.add(4, features);
        Assert.assertEquals(1.75, features.get(AttributeSummary.Q1).doubleValue(), 1e-12);
        Assert.assertEquals(2.5, features.get(AttributeSummary.MEDIAN).doubleValue(), 1e-12);
        Assert.assertEquals(3.25, features.get(AttributeSummary.Q3).doubleValue(), 1e-12);

        // other features are left untouched
        Assert.assertEquals(42.0, features.get(AttributeSummary.MEAN).doubleValue(), 0);
    }

    @Test
    public void givenManyValues_whenAdd_thenFeaturesAreCloseToExactQuartilesAndOrdered() {
        Random random = new Random(13);
        QuartileTracker tracker = new QuartileTracker();
        Map<String, Number> features = new HashMap<>();
        double[] values = new double[20_000];
        for (int i = 0; i < values.length; ++i) {
            values[i] = random.nextDouble() * 1000;
            tracker.add(values[i], features);
        }
        Arrays.sort(values);

        double q1 = features.get(AttributeSummary.Q1).doubleValue();
        double median = features.get(AttributeSummary.MEDIAN).doubleValue();
        double q3 = features.get(AttributeSummary.Q3).doubleValue();

        Assert.assertEquals(QuartileTracker.exactQuantile(values, 0.25), q1, 10);
        Assert.assertEquals(QuartileTracker.exactQuantile(values, 0.5), median, 10);
        Assert.assertEquals(QuartileTracker.exactQuantile(values, 0.75), q3, 10);
        Assert.assertTrue(q1 <= median && median <= q3);
    }
}
