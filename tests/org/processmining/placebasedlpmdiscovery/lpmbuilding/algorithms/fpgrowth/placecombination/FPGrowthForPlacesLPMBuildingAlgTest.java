package org.processmining.placebasedlpmdiscovery.lpmbuilding.algorithms.fpgrowth.placecombination;

import org.deckfour.xes.extension.std.XConceptExtension;
import org.deckfour.xes.factory.XFactory;
import org.deckfour.xes.factory.XFactoryRegistry;
import org.deckfour.xes.model.XEvent;
import org.deckfour.xes.model.XLog;
import org.deckfour.xes.model.XTrace;
import org.junit.Assert;
import org.junit.Test;
import org.processmining.mockobjects.MockPlaces;
import org.processmining.placebasedlpmdiscovery.lpmdiscovery.PlaceBasedLPMDiscovery;
import org.processmining.placebasedlpmdiscovery.lpmevaluation.results.StandardLPMEvaluationResultId;
import org.processmining.placebasedlpmdiscovery.lpmevaluation.results.concrete.FittingWindowsEvaluationResult;
import org.processmining.placebasedlpmdiscovery.model.LocalProcessModel;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.discovery.LPMDiscoveryResult;
import org.processmining.placebasedlpmdiscovery.prom.PlacesProvider;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Branch combinations (concurrency cardinality > 1) must not report an LPM again for a window in which it is
 * already present for the same replayed events, otherwise collectors without their own de-duplication (e.g. fitting
 * windows) count that occurrence more than once. The same LPM replaying different events is a different occurrence
 * and is counted separately, as in the local tree.
 */
public class FPGrowthForPlacesLPMBuildingAlgTest {

    private static final XFactory FACTORY = XFactoryRegistry.instance().currentDefault();

    private static XTrace trace(String... activities) {
        XTrace trace = FACTORY.createTrace();
        for (String activity : activities) {
            XEvent event = FACTORY.createEvent();
            XConceptExtension.instance().assignName(event, activity);
            trace.add(event);
        }
        return trace;
    }

    private static FittingWindowsEvaluationResult discoverFittingWindowsOfAbc(int concurrencyLimit, XTrace... traces) {
        Set<Place> places = new HashSet<>(Arrays.asList(
                MockPlaces.getSequencePlace_ab(),
                MockPlaces.getSequencePlace_bc()));
        return discoverFittingWindows(places, 2, 3, concurrencyLimit, traces);
    }

    /**
     * Runs the discovery and returns the fitting windows result of the only discovered LPM with the given number of
     * places.
     */
    private static FittingWindowsEvaluationResult discoverFittingWindows(Set<Place> places, int lpmPlaceCount,
                                                                         int proximity, int concurrencyLimit,
                                                                         XTrace... traces) {
        XLog log = FACTORY.createLog();
        log.addAll(Arrays.asList(traces));

        LPMDiscoveryResult result = new PlaceBasedLPMDiscovery(l -> PlacesProvider.fromSet(places),
                100, proximity, concurrencyLimit).from(log);

        List<LocalProcessModel> lpms = result.getAllLPMs().stream()
                .filter(lpm -> lpm.getPlaces().size() == lpmPlaceCount)
                .collect(Collectors.toList());
        Assert.assertEquals("Expected exactly one LPM with " + lpmPlaceCount + " places", 1, lpms.size());
        return lpms.get(0).getAdditionalInfo().getEvaluationResult(
                StandardLPMEvaluationResultId.FittingWindowsEvaluationResult.name(),
                FittingWindowsEvaluationResult.class);
    }

    @Test
    public void givenConcurrencyCombinations_whenDiscover_thenFittingWindowCountedOnce() {
        // with concurrency 2, a -> b -> c is found directly in window [a,b,c] and also as the join of a -> b and
        // b -> c; the join must be skipped since the lpm is already in the window
        FittingWindowsEvaluationResult fitting = discoverFittingWindowsOfAbc(2, trace("a", "b", "c"));

        Assert.assertEquals(1, fitting.getCount());
    }

    @Test
    public void givenConcurrencyCombinations_whenDiscover_thenSameCountsAsWithoutCombinations() {
        XTrace[] traces = {
                trace("a", "b", "c", "x", "y"),
                trace("a", "b", "c", "x", "y"),
                trace("a", "b", "a", "b"),
                trace("x", "a", "b", "c", "b", "c")};

        FittingWindowsEvaluationResult withoutCombinations = discoverFittingWindowsOfAbc(1, traces);
        FittingWindowsEvaluationResult withCombinations = discoverFittingWindowsOfAbc(2, traces);

        Assert.assertEquals(withoutCombinations.getCount(), withCombinations.getCount());
        Assert.assertEquals(withoutCombinations.getTotal(), withCombinations.getTotal());
        Assert.assertEquals(withoutCombinations.getResult(), withCombinations.getResult(), 1e-9);
    }

    @Test
    public void givenSameBranchTwiceInWindow_whenCombinedWithAnotherBranch_thenEachSubsequenceCounted() {
        // the fork {a -> b, a -> c} is only found by combining branches. In window [a,b,c,b], a -> b appears twice
        // (b at position 1 and at position 3); joining each instance with a -> c gives the same fork, but replaying
        // different events (positions 0,1,2 and 0,2,3), so both are kept, like the local tree keeps both a -> b.
        // The fork fits window [a,b,c] once and window [a,b,c,b] twice.
        Set<Place> places = new HashSet<>(Arrays.asList(
                MockPlaces.getSequencePlace("a", "b"),
                MockPlaces.getSequencePlace("a", "c")));

        FittingWindowsEvaluationResult fitting = discoverFittingWindows(places, 2, 4, 2,
                trace("a", "b", "c", "b"));

        Assert.assertEquals(3, fitting.getCount());
    }

    @Test
    public void givenDifferentBranchPairsWithSameUnion_whenDiscover_thenSameSubsequenceCountedOnce() {
        // in window [a,b,c,d], {a -> b, b -> c} + {b -> d}, {a -> b, b -> c} + {a -> b, b -> d} and
        // {b -> c} + {a -> b, b -> d} all join into {a -> b, b -> c, b -> d} replaying the same events
        // (positions 0,1,2,3); it is not found without combining and must be kept only once
        Set<Place> places = new HashSet<>(Arrays.asList(
                MockPlaces.getSequencePlace("a", "b"),
                MockPlaces.getSequencePlace("b", "c"),
                MockPlaces.getSequencePlace("b", "d")));

        FittingWindowsEvaluationResult fitting = discoverFittingWindows(places, 3, 4, 2,
                trace("a", "b", "c", "d"));

        Assert.assertEquals(1, fitting.getCount());
    }
}
