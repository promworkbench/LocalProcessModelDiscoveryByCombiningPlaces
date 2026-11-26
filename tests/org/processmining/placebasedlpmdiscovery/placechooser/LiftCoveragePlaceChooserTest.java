package org.processmining.placebasedlpmdiscovery.placechooser;

import org.junit.Assert;
import org.junit.Test;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.logs.EventLog;
import org.processmining.placebasedlpmdiscovery.model.logs.XLogWrapper;
import org.processmining.placebasedlpmdiscovery.placechooser.LiftCoveragePlaceChooser.ScoredPlace;

import java.util.*;
import java.util.stream.Collectors;

public class LiftCoveragePlaceChooserTest {

    private static final long[] NO_EVENTS = new long[0];

    private static ScoredPlace withEvents(ScoredPlace sp, int... events) {
        for (int event : events)
            sp.events.set(event);
        return sp;
    }

    private static EventLog log(List<List<String>> traces) {
        return XLogWrapper.fromListOfTracesAsListStrings(traces);
    }

    private static List<String> trace(String... activities) {
        return Arrays.asList(activities);
    }

    private static LiftCoveragePlaceChooser chooser(EventLog log, int proximity, double minSupport) {
        PlaceChooserParameters parameters = new PlaceChooserParameters(
                log.getActivities().stream().map(a -> a.getName()).collect(Collectors.toSet()));
        return new LiftCoveragePlaceChooser(log, parameters, proximity, minSupport);
    }

    private static ScoredPlace scoredPlace(String place, long support, long inputWindows, long outputWindows,
                                           long total) {
        ScoredPlace sp = new ScoredPlace(Place.from(place));
        sp.support = support;
        sp.inputWindows = inputWindows;
        sp.outputWindows = outputWindows;
        sp.total = total;
        return sp;
    }

    private static ScoredPlace find(List<ScoredPlace> scored, String place) {
        Place p = Place.from(place);
        return scored.stream().filter(sp -> sp.place.equals(p)).findFirst()
                .orElseThrow(() -> new AssertionError("Place " + place + " was not scored."));
    }

    @Test
    public void givenTraceAbAndProximity2_whenScore_thenWindowCountsAndLift() {
        // windows (padded): [a], [a, b], [b] -> N = 3, W(a) = 2, W(b) = 2, W(a >> b) = 1
        EventLog log = log(Collections.singletonList(trace("a", "b")));
        List<ScoredPlace> scored = chooser(log, 2, 0)
                .score(Arrays.asList(Place.from("a | b"), Place.from("b | a")));

        ScoredPlace ab = find(scored, "a | b");
        Assert.assertEquals(3, ab.total);
        Assert.assertEquals(2, ab.inputWindows);
        Assert.assertEquals(2, ab.outputWindows);
        Assert.assertEquals(1, ab.support);
        Assert.assertEquals(1.0 * 3 / (2 * 2), ab.getLift(), 1e-9);

        ScoredPlace ba = find(scored, "b | a");
        Assert.assertEquals(0, ba.support);
        Assert.assertEquals(0, ba.getLift(), 1e-9);
    }

    @Test
    public void givenTracesWeighted_whenScore_thenWindowsCountedPerTrace() {
        // the same variant twice counts every window twice
        EventLog log = log(Arrays.asList(trace("a", "b"), trace("a", "b")));
        ScoredPlace ab = find(chooser(log, 2, 0).score(Collections.singletonList(Place.from("a | b"))), "a | b");

        Assert.assertEquals(6, ab.total);
        Assert.assertEquals(2, ab.support);
    }

    @Test
    public void givenChoiceAfterA_whenScore_thenChoicePlaceHasSameLiftAsSequencePlaces() {
        // windows: [a], [a, b], [b], [a], [a, c], [c] -> N = 6, W(a) = 4, W(b) = W(c) = 2, W(b or c) = 4
        EventLog log = log(Arrays.asList(trace("a", "b"), trace("a", "c")));
        List<ScoredPlace> scored = chooser(log, 2, 0).score(Arrays.asList(
                Place.from("a | b"), Place.from("a | c"), Place.from("a | b, c")));

        ScoredPlace choice = find(scored, "a | b, c");
        Assert.assertEquals(4, choice.outputWindows);
        Assert.assertEquals(2, choice.support);
        Assert.assertEquals(2.0 * 6 / (4 * 4), choice.getLift(), 1e-9);
        // b and c are merged into one event, so the choice is not favoured over its branches
        Assert.assertEquals(find(scored, "a | b").getLift(), choice.getLift(), 1e-9);
        Assert.assertEquals(find(scored, "a | c").getLift(), choice.getLift(), 1e-9);
    }

    @Test
    public void givenInputAfterOutputOnly_whenScore_thenNoSupport() {
        // b occurs before a in the window, but the place needs a before b
        EventLog log = log(Collections.singletonList(trace("b", "a")));
        ScoredPlace ab = find(chooser(log, 3, 0).score(Collections.singletonList(Place.from("a | b"))), "a | b");

        Assert.assertEquals(0, ab.support);
    }

    private static BitSet bits(int... indexes) {
        BitSet bits = new BitSet();
        for (int index : indexes)
            bits.set(index);
        return bits;
    }

    @Test
    public void givenBudget_whenChoose_thenCoverageBeforeHigherLift() {
        // (x | y) has the lowest lift, but it is the only place covering x and y
        List<ScoredPlace> scored = Arrays.asList(
                scoredPlace("a | b", 50, 50, 50, 100),  // lift 2
                scoredPlace("b | a", 40, 50, 50, 100),  // lift 1.6
                scoredPlace("x | y", 10, 50, 50, 100)); // lift 0.4

        Set<Place> chosen = LiftCoveragePlaceChooser.selectScored(scored, NO_EVENTS, 2, 0);

        Assert.assertEquals(new HashSet<>(Arrays.asList(Place.from("a | b"), Place.from("x | y"))), chosen);
    }

    @Test
    public void givenRemainingBudget_whenChoose_thenFilledByLift() {
        List<ScoredPlace> scored = Arrays.asList(
                scoredPlace("a | b", 50, 50, 50, 100),  // lift 2, covers a and b
                scoredPlace("b | a", 40, 50, 50, 100),  // lift 1.6
                scoredPlace("a, b | b", 30, 50, 50, 100), // lift 1.2
                scoredPlace("a | a, b", 35, 50, 50, 100)); // lift 1.4

        Set<Place> chosen = LiftCoveragePlaceChooser.selectScored(scored, NO_EVENTS, 3, 0);

        Assert.assertEquals(new HashSet<>(Arrays.asList(
                Place.from("a | b"), Place.from("b | a"), Place.from("a | a, b"))), chosen);
    }

    @Test
    public void givenTraceAndProximity3_whenCoverEvents_thenEventsWithinProximityCovered() {
        // events 0..3 = a, b, c, d; with proximity 3 the output has to be at most 2 events after the input
        EventLog log = log(Collections.singletonList(trace("a", "b", "c", "d")));
        LiftCoveragePlaceChooser chooser = chooser(log, 3, 0);
        List<ScoredPlace> scored = chooser.score(Arrays.asList(
                Place.from("a | b"), Place.from("a | c"), Place.from("a | d"), Place.from("b | a"),
                Place.from("a | b, d")));
        long[] weights = chooser.coverEvents(scored);

        Assert.assertArrayEquals(new long[]{1, 1, 1, 1}, weights);
        Assert.assertEquals(bits(0, 1), find(scored, "a | b").events);
        Assert.assertEquals(bits(0, 2), find(scored, "a | c").events);
        Assert.assertEquals(bits(), find(scored, "a | d").events);
        Assert.assertEquals(bits(), find(scored, "b | a").events);
        Assert.assertEquals(bits(0, 1), find(scored, "a | b, d").events);
    }

    @Test
    public void givenVariantTwice_whenCoverEvents_thenEventsWeightedByTraceCount() {
        EventLog log = log(Arrays.asList(trace("a", "b"), trace("a", "b"), trace("x", "y")));
        LiftCoveragePlaceChooser chooser = chooser(log, 2, 0);
        long[] weights = chooser.coverEvents(chooser.score(Collections.singletonList(Place.from("a | b"))));

        long[] sorted = weights.clone();
        Arrays.sort(sorted);
        Assert.assertArrayEquals(new long[]{1, 1, 2, 2}, sorted);
    }

    @Test
    public void givenRedundantPlaceWithHigherLift_whenChoose_thenPlaceCoveringNewEventsChosen() {
        // after (a | b), (b | a) covers no new events, while (a, b | b) does, although its lift is lower
        long[] weights = {1, 1, 1, 1, 1, 1};
        List<ScoredPlace> scored = Arrays.asList(
                withEvents(scoredPlace("a | b", 50, 50, 50, 100), 0, 1, 2, 3),    // lift 2
                withEvents(scoredPlace("b | a", 40, 50, 50, 100), 0, 1, 2, 3),    // lift 1.6
                withEvents(scoredPlace("a, b | b", 30, 50, 50, 100), 4, 5));      // lift 1.2

        Set<Place> chosen = LiftCoveragePlaceChooser.selectScored(scored, weights, 2, 0);

        Assert.assertEquals(new HashSet<>(Arrays.asList(Place.from("a | b"), Place.from("a, b | b"))), chosen);
    }

    @Test
    public void givenEventWeights_whenChoose_thenMoreFrequentEventsFirst() {
        // (b | a) covers one event of a variant with 10 traces, (a, b | b) two events of a variant with 1 trace
        long[] weights = {1, 1, 10, 1, 1};
        List<ScoredPlace> scored = Arrays.asList(
                withEvents(scoredPlace("a | b", 50, 50, 50, 100), 0, 1),
                withEvents(scoredPlace("b | a", 40, 50, 50, 100), 2),
                withEvents(scoredPlace("a, b | b", 45, 50, 50, 100), 3, 4));

        Set<Place> chosen = LiftCoveragePlaceChooser.selectScored(scored, weights, 2, 0);

        Assert.assertEquals(new HashSet<>(Arrays.asList(Place.from("a | b"), Place.from("b | a"))), chosen);
    }

    @Test
    public void givenLiftBelowOne_whenChoose_thenNotChosenForEventCoverage() {
        // (a, b | b) covers new events, but its lift 0.8 is below chance, so the budget goes to (b | a) by lift
        long[] weights = {1, 1, 1, 1, 1, 1};
        List<ScoredPlace> scored = Arrays.asList(
                withEvents(scoredPlace("a | b", 50, 50, 50, 100), 0, 1, 2, 3),    // lift 2
                withEvents(scoredPlace("b | a", 40, 50, 50, 100), 0, 1, 2, 3),    // lift 1.6
                withEvents(scoredPlace("a, b | b", 20, 50, 50, 100), 4, 5));      // lift 0.8

        Set<Place> chosen = LiftCoveragePlaceChooser.selectScored(scored, weights, 2, 0);

        Assert.assertEquals(new HashSet<>(Arrays.asList(Place.from("a | b"), Place.from("b | a"))), chosen);
    }

    @Test
    public void givenMinSupport_whenChoose_thenRarePlacesDropped() {
        List<ScoredPlace> scored = Arrays.asList(
                scoredPlace("a | b", 50, 50, 50, 100), // lift 2
                scoredPlace("x | y", 1, 1, 1, 100));   // lift 100, but support 1 % of the windows

        Assert.assertEquals(Collections.singleton(Place.from("a | b")),
                LiftCoveragePlaceChooser.selectScored(scored, NO_EVENTS, 10, 0.05));
        Assert.assertEquals(2, LiftCoveragePlaceChooser.selectScored(scored, NO_EVENTS, 10, 0.01).size());
    }

    @Test
    public void givenNoSupport_whenChoose_thenPlaceDroppedEvenWithoutMinSupport() {
        List<ScoredPlace> scored = Arrays.asList(
                scoredPlace("a | b", 50, 50, 50, 100),
                scoredPlace("b | a", 0, 50, 50, 100));

        Assert.assertEquals(Collections.singleton(Place.from("a | b")),
                LiftCoveragePlaceChooser.selectScored(scored, NO_EVENTS, 10, 0));
    }

    @Test
    public void givenLog_whenChoose_thenAtMostCountPlacesAndSelfLoopsRemoved() {
        EventLog log = log(Arrays.asList(
                trace("a", "b", "c", "d"), trace("a", "c", "b", "d"), trace("a", "e", "d")));
        Set<Place> places = new HashSet<>(Arrays.asList(
                Place.from("a | b"), Place.from("a | c"), Place.from("a | e"), Place.from("b | d"),
                Place.from("c | d"), Place.from("e | d"), Place.from("a | b, e"), Place.from("b, e | d"),
                Place.from("a | a")));

        Set<Place> all = chooser(log, 4, 0).choose(places, 100);
        Set<Place> three = chooser(log, 4, 0).choose(places, 3);

        Assert.assertEquals(8, all.size());
        Assert.assertFalse(all.contains(Place.from("a | a")));
        Assert.assertEquals(3, three.size());
        Assert.assertTrue(all.containsAll(three));
    }

    @Test
    public void givenFactory_whenCreate_thenLiftCoverageChooser() {
        EventLog log = log(Collections.singletonList(trace("a", "b")));
        PlaceChooserParameters parameters = new PlaceChooserParameters(new HashSet<>(Arrays.asList("a", "b")));

        Assert.assertTrue(PlaceChooserFactory.liftCoverage().create(log, parameters, 3)
                instanceof LiftCoveragePlaceChooser);
        Assert.assertTrue(parameters.getPlaceChooserFactory().create(log, parameters, 3)
                instanceof MainPlaceChooser);
    }
}
