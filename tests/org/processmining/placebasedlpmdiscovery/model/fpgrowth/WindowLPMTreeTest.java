package org.processmining.placebasedlpmdiscovery.model.fpgrowth;

import org.apache.commons.math3.util.Pair;
import org.junit.Assert;
import org.junit.Test;
import org.processmining.mockobjects.MockPlaces;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.Transition;
import org.processmining.placebasedlpmdiscovery.utils.PlaceUtils;

import java.util.*;

/**
 * The replayed event indices of the LPMs in the local tree identify which events of the window an LPM replays.
 * They are compared as lists when de-duplicating branch combinations in FPGrowthForPlacesLPMBuildingAlg, so they
 * must be strictly increasing (sorted, without duplicates).
 */
public class WindowLPMTreeTest {

    /**
     * Feeds the whole trace as one window to a local tree, the same way FPGrowthForPlacesLPMBuildingAlg does, and
     * returns the nodes of the valid LPMs.
     */
    private static Set<WindowLPMTreeNode> buildLpmNodes(Set<Place> places, String... trace) {
        Map<String, Integer> labelMap = new HashMap<>();
        for (Transition transition : PlaceUtils.getAllTransitions(places))
            labelMap.putIfAbsent(transition.getLabel(), labelMap.size());
        for (String activity : trace)
            labelMap.putIfAbsent(activity, labelMap.size());
        Map<Pair<Integer, Integer>, Set<Place>> inoutPlaces =
                PlaceUtils.getInoutTransitionPlaceSetMapping(places, labelMap);

        WindowLPMTree tree = new WindowLPMTree(trace.length);
        for (int end = 0; end < trace.length; ++end) {
            int newEvent = labelMap.get(trace[end]);
            for (int i = 0; i < end; ++i) {
                int inEvent = labelMap.get(trace[i]);
                tree.add(inEvent, i, newEvent, end,
                        inoutPlaces.getOrDefault(new Pair<>(inEvent, newEvent), new HashSet<>()),
                        new HashSet<>(), labelMap::get);
            }
            tree.tryAddNullChildren(newEvent, end);
        }
        return tree.getNullNodes();
    }

    private static void assertStrictlyIncreasingIndices(Set<Place> places, String... trace) {
        Set<WindowLPMTreeNode> nodes = buildLpmNodes(places, trace);
        Assert.assertFalse("No LPMs built for " + Arrays.toString(trace), nodes.isEmpty());
        for (WindowLPMTreeNode node : nodes) {
            List<Integer> indices = node.getReplayedEventsIndices();
            for (int i = 1; i < indices.size(); ++i) {
                Assert.assertTrue("Replayed event indices " + indices + " for " + Arrays.toString(trace) +
                        " are not strictly increasing", indices.get(i - 1) < indices.get(i));
            }
        }
    }

    @Test
    public void givenChain_whenBuild_thenReplayedEventIndicesStrictlyIncreasing() {
        Set<Place> places = new HashSet<>(Arrays.asList(
                MockPlaces.getSequencePlace("a", "b"),
                MockPlaces.getSequencePlace("b", "c"),
                MockPlaces.getSequencePlace("c", "d")));

        assertStrictlyIncreasingIndices(places, "a", "b", "c", "d");
    }

    @Test
    public void givenRepeatedActivities_whenBuild_thenReplayedEventIndicesStrictlyIncreasing() {
        Set<Place> places = new HashSet<>(Arrays.asList(
                MockPlaces.getSequencePlace("a", "b"),
                MockPlaces.getSequencePlace("b", "c"),
                MockPlaces.getSequencePlace("a", "c"),
                MockPlaces.getSequencePlace("b", "d")));

        assertStrictlyIncreasingIndices(places, "a", "b", "c", "b", "d");
        assertStrictlyIncreasingIndices(places, "a", "b", "b", "c", "c");
        assertStrictlyIncreasingIndices(places, "a", "a", "b", "c");
        assertStrictlyIncreasingIndices(places, "b", "a", "c", "b", "c");
    }

    @Test
    public void givenChoices_whenBuild_thenReplayedEventIndicesStrictlyIncreasing() {
        Set<Place> places = new HashSet<>(Arrays.asList(
                MockPlaces.getChoiceOutPlace(),
                MockPlaces.getChoiceInPlace(),
                MockPlaces.getSequencePlace("c", "a")));

        assertStrictlyIncreasingIndices(places, "a", "b", "c", "a", "c");
        assertStrictlyIncreasingIndices(places, "a", "c", "b", "c");
    }

    /**
     * Asserts that the tree builds exactly the expected occurrences, each given by its replayed event indices, and
     * none of them more than once.
     */
    private static void assertOccurrences(Set<Place> places, String[] trace, String... expectedIndices) {
        List<String> actual = new ArrayList<>();
        for (WindowLPMTreeNode node : buildLpmNodes(places, trace))
            actual.add(node.getReplayedEventsIndices().toString());
        Collections.sort(actual);

        List<String> expected = new ArrayList<>(Arrays.asList(expectedIndices));
        Collections.sort(expected);
        Assert.assertEquals("Occurrences for " + Arrays.toString(trace), expected, actual);
    }

    @Test
    public void givenOutputActivityRepeated_whenExtendingFromLaterOccurrence_thenNoDuplicateOccurrence() {
        // a -> b is built for b at 1 and for b at 3; only the one for b at 3 is extended with b -> d from b at 3,
        // so {a -> b, b -> d} over [0, 3, 4] is built once
        Set<Place> places = new HashSet<>(Arrays.asList(
                MockPlaces.getSequencePlace("a", "b"),
                MockPlaces.getSequencePlace("b", "c"),
                MockPlaces.getSequencePlace("a", "c"),
                MockPlaces.getSequencePlace("b", "d")));

        assertOccurrences(places, new String[]{"a", "b", "c", "b", "d"},
                "[0, 1]", "[0, 2]", "[0, 3]", "[1, 2]", "[1, 4]", "[3, 4]",
                "[0, 1, 2]", "[0, 1, 4]", "[0, 3, 4]");
    }

    @Test
    public void givenMiddleActivityRepeated_whenBuild_thenEachOccurrenceOnce() {
        // a -> b is built for b at 1 and for b at 2; {a -> b, b -> c} is built once for each pair of b and c
        Set<Place> places = new HashSet<>(Arrays.asList(
                MockPlaces.getSequencePlace("a", "b"),
                MockPlaces.getSequencePlace("b", "c"),
                MockPlaces.getSequencePlace("a", "c")));

        assertOccurrences(places, new String[]{"a", "b", "b", "c", "c"},
                "[0, 1]", "[0, 2]", "[0, 3]", "[0, 4]", "[1, 3]", "[1, 4]", "[2, 3]", "[2, 4]",
                "[0, 1, 3]", "[0, 1, 4]", "[0, 2, 3]", "[0, 2, 4]");
    }
}
