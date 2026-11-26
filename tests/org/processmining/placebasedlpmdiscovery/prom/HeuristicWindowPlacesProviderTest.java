package org.processmining.placebasedlpmdiscovery.prom;

import org.junit.Assert;
import org.junit.Test;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.logs.EventLog;
import org.processmining.placebasedlpmdiscovery.model.logs.XLogWrapper;
import org.processmining.placebasedlpmdiscovery.prom.HeuristicWindowPlacesProvider.WindowStatistics;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

public class HeuristicWindowPlacesProviderTest {

    private static EventLog log(List<String>... traces) {
        return XLogWrapper.fromListOfTracesAsListStrings(Arrays.asList(traces));
    }

    private static List<String> trace(String... activities) {
        return Arrays.asList(activities);
    }

    private static Set<Place> provide(EventLog log, int proximity) {
        return new HeuristicWindowPlacesProvider(log, proximity,
                HeuristicWindowPlacesProvider.DEFAULT_DEPENDENCY_THRESHOLD,
                HeuristicWindowPlacesProvider.DEFAULT_XOR_THRESHOLD, 0).provide();
    }

    @Test
    public void givenTraceAbc_whenStatistics_thenWindowCounts() {
        // windows (padded, size 3): [a], [a,b], [a,b,c], [b,c], [c]
        WindowStatistics stats = WindowStatistics.of(log(trace("a", "b", "c")), 3);

        Assert.assertEquals(5, stats.total);
        Assert.assertEquals(2, stats.follows("a", "b"));
        Assert.assertEquals(1, stats.follows("a", "c"));
        Assert.assertEquals(2, stats.follows("b", "c"));
        Assert.assertEquals(0, stats.follows("b", "a"));
        Assert.assertEquals(1L, (long) stats.bothFollow.get(new HeuristicWindowPlacesProvider.Triple("a", "b", "c")));
        Assert.assertEquals(1L, (long) stats.bothPrecede.get(new HeuristicWindowPlacesProvider.Triple("c", "a", "b")));
    }

    @Test
    public void givenBranchesInWindowOrderNotSorted_whenStatistics_thenLookupInEitherOrder() {
        // c occurs before b in the window, but the key does not depend on the order of the branches
        WindowStatistics stats = WindowStatistics.of(log(trace("a", "c", "b")), 3);
        HeuristicWindowPlacesProvider.Triple sorted = new HeuristicWindowPlacesProvider.Triple("a", "b", "c");
        HeuristicWindowPlacesProvider.Triple swapped = new HeuristicWindowPlacesProvider.Triple("a", "c", "b");

        Assert.assertEquals(sorted, swapped);
        Assert.assertEquals(sorted.hashCode(), swapped.hashCode());
        Assert.assertEquals(1L, (long) stats.bothFollow.get(swapped));
        Assert.assertEquals(1L, (long) stats.bothPrecede.get(new HeuristicWindowPlacesProvider.Triple("b", "c", "a")));
    }

    @Test
    public void givenExclusiveChoice_whenProvide_thenSplitAndJoinPlaces() {
        Set<Place> places = provide(log(trace("a", "b", "d"), trace("a", "c", "d")), 4);

        Assert.assertTrue(places.contains(Place.from("a | b")));
        Assert.assertTrue(places.contains(Place.from("a | c")));
        Assert.assertTrue(places.contains(Place.from("b | d")));
        Assert.assertTrue(places.contains(Place.from("c | d")));
        Assert.assertTrue(places.contains(Place.from("a | b, c")));
        Assert.assertTrue(places.contains(Place.from("b, c | d")));
    }

    @Test
    public void givenConcurrency_whenProvide_thenNoPlaceBetweenConcurrentActivitiesAndNoChoicePlace() {
        Set<Place> places = provide(log(trace("a", "b", "c", "d"), trace("a", "c", "b", "d")), 4);

        Assert.assertFalse(places.contains(Place.from("b | c")));
        Assert.assertFalse(places.contains(Place.from("c | b")));
        Assert.assertFalse(places.contains(Place.from("a | b, c")));
        Assert.assertFalse(places.contains(Place.from("b, c | d")));
        Assert.assertTrue(places.contains(Place.from("a | b")));
        Assert.assertTrue(places.contains(Place.from("a | c")));
        Assert.assertTrue(places.contains(Place.from("b | d")));
        Assert.assertTrue(places.contains(Place.from("c | d")));
    }

    @Test
    public void givenLoop_whenStatistics_thenCloserPairsWeighMore() {
        // b x a d b: b >> x at distance 1, x >> b at distance 3
        WindowStatistics stats = WindowStatistics.of(log(trace("b", "x", "a", "d", "b")), 5);

        Assert.assertTrue(stats.weightedFollows("b", "x") > stats.weightedFollows("x", "b"));
        // two (padded) windows contain both x and the later b, each counts 1/3
        Assert.assertEquals(2.0 / 3, stats.weightedFollows("x", "b"), 1e-9);
    }

    @Test
    public void givenLoopWithChoice_whenProvide_thenChoicePlaceDespiteLaterIterations() {
        // artificialSmall.xes: in the loop, the b of the next iteration follows x and y a few events later
        Set<Place> places = provide(log(
                trace("s", "b", "a", "x", "a", "d", "b", "a", "a", "a", "y", "d", "a", "b", "y", "a", "a", "d", "a",
                        "e"),
                trace("s", "a", "a", "a", "b", "x", "a", "d", "b", "a", "x", "a", "d", "a", "a", "a", "a", "b", "x",
                        "d", "b", "a", "x", "d", "e")), 7);

        Assert.assertTrue(places.contains(Place.from("b | x, y")));
    }

    @Test
    public void givenMostlyOneOrder_whenProvide_thenOnlyDominantDirection() {
        // a before b 5 times, b before a once: dep(a, b) = (5 - 1) / 7 = 0.57, dep(b, a) is negative
        Set<Place> places = provide(log(trace("a", "b"), trace("a", "b"), trace("a", "b"), trace("a", "b"),
                trace("a", "b"), trace("b", "a")), 2);

        Assert.assertTrue(places.contains(Place.from("a | b")));
        Assert.assertFalse(places.contains(Place.from("b | a")));
    }

    @Test
    public void givenMinSupport_whenProvide_thenRarePairsDropped() {
        EventLog log = log(trace("a", "b"), trace("a", "b"), trace("a", "b"), trace("x", "y"));
        // 12 windows, W(x >> y) = 1
        Set<Place> all = new HeuristicWindowPlacesProvider(log, 2, 0.5, 0.1, 0).provide();
        Set<Place> frequent = new HeuristicWindowPlacesProvider(log, 2, 0.5, 0.1, 0.1).provide();

        Assert.assertTrue(all.contains(Place.from("x | y")));
        Assert.assertFalse(frequent.contains(Place.from("x | y")));
        Assert.assertTrue(frequent.contains(Place.from("a | b")));
    }

    @Test
    public void givenSelfLoop_whenProvide_thenNoSelfLoopPlace() {
        Set<Place> places = provide(log(trace("a", "a", "b")), 3);

        Assert.assertFalse(places.contains(Place.from("a | a")));
        Assert.assertTrue(places.contains(Place.from("a | b")));
    }
}
