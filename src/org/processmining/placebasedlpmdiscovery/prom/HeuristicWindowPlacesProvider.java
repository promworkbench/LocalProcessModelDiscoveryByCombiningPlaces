package org.processmining.placebasedlpmdiscovery.prom;

import org.deckfour.xes.model.XLog;
import org.processmining.eventlogs.window.WindowBasedEventLog;
import org.processmining.placebasedlpmdiscovery.lpmevaluation.logs.SlidingWindowInfo;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.Transition;
import org.processmining.placebasedlpmdiscovery.model.logs.EventLog;
import org.processmining.placebasedlpmdiscovery.model.logs.XLogWrapper;
import org.processmining.placebasedlpmdiscovery.model.logs.activities.Activity;

import java.util.*;

/**
 * A PlacesProvider that uses Heuristic-Miner-style measures, computed over the sliding windows of the log, to decide
 * which places are plausible. It does not limit the number of places; choosing among them is left to the
 * {@link org.processmining.placebasedlpmdiscovery.placechooser.PlaceChooser}.
 * <p>
 * All counts are numbers of windows of size proximity (weighted by how often they occur), where W(a &gt;&gt; b) is the
 * number of windows in which some a occurs before some b, and N is the number of windows.
 * <ul>
 *     <li><b>Sequence places</b> (a | b): created when b follows a often enough, W(a &gt;&gt; b) &ge; minSupport * N,
 *     and mostly in that order, dep(a, b) = (D(a &gt;&gt; b) - D(b &gt;&gt; a)) / (D(a &gt;&gt; b) + D(b &gt;&gt; a)
 *     + 1)
 *     &ge; dependencyThreshold. D(a &gt;&gt; b) is W(a &gt;&gt; b) where each window counts 1/d, with d the
 *     distance from the closest a to a later b in the window. Without the distance, in a loop the b of the next
 *     iteration makes a far-away b &gt;&gt; a count as much as the direct a &gt;&gt; b. Pairs that occur in both
 *     orders (concurrency) get no place.</li>
 *     <li><b>Choice split places</b> (a | b, c): created when (a | b) and (a | c) are sequence places, and b and c
 *     rarely both follow a in the same window, i.e.,
 *     W(a &gt;&gt; b and a &gt;&gt; c) / (W(a &gt;&gt; b) + W(a &gt;&gt; c) + 1) &lt; xorThreshold. Otherwise b and
 *     c are
 *     treated as concurrent after a, and only the two sequence places are kept.</li>
 *     <li><b>Choice join places</b> (b, c | d): the same, with W(b &gt;&gt; d and c &gt;&gt; d).</li>
 * </ul>
 * Choice places have at most two branches. Self-loop places are not created.
 */
public class HeuristicWindowPlacesProvider implements PlacesProvider {

    public static final double DEFAULT_DEPENDENCY_THRESHOLD = 0.5;
    public static final double DEFAULT_XOR_THRESHOLD = 0.1;
    public static final double DEFAULT_MIN_SUPPORT = 0.001;

    private final EventLog log;
    private final int proximity;
    private final double dependencyThreshold;
    private final double xorThreshold;
    private final double minSupport;

    public HeuristicWindowPlacesProvider(XLog log, int proximity) {
        this(new XLogWrapper(log), proximity, DEFAULT_DEPENDENCY_THRESHOLD, DEFAULT_XOR_THRESHOLD, DEFAULT_MIN_SUPPORT);
    }

    public HeuristicWindowPlacesProvider(EventLog log, int proximity, double dependencyThreshold,
                                         double xorThreshold, double minSupport) {
        if (proximity < 2)
            throw new IllegalArgumentException("The proximity should be at least 2, but was " + proximity + ".");
        if (dependencyThreshold < -1 || dependencyThreshold > 1)
            throw new IllegalArgumentException("The dependency threshold should be in [-1, 1], but was "
                    + dependencyThreshold + ".");
        if (xorThreshold < 0 || xorThreshold > 1)
            throw new IllegalArgumentException("The XOR threshold should be in [0, 1], but was " + xorThreshold + ".");
        if (minSupport < 0 || minSupport > 1)
            throw new IllegalArgumentException("The minimal support should be in [0, 1], but was " + minSupport + ".");
        this.log = log;
        this.proximity = proximity;
        this.dependencyThreshold = dependencyThreshold;
        this.xorThreshold = xorThreshold;
        this.minSupport = minSupport;
    }

    static double dependency(double ab, double ba) {
        return 1.0 * (ab - ba) / (ab + ba + 1);
    }

    /**
     * All unordered pairs of different labels, with the smaller label first.
     */
    private static List<Pair> pairs(List<String> labels) {
        List<String> sorted = new ArrayList<>(labels);
        Collections.sort(sorted);
        List<Pair> pairs = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++)
            for (int j = i + 1; j < sorted.size(); j++)
                pairs.add(new Pair(sorted.get(i), sorted.get(j)));
        return pairs;
    }

    private static Place place(List<String> inputs, List<String> outputs) {
        Place place = new Place();
        for (String input : inputs)
            place.addInputTransition(new Transition(input, false));
        for (String output : outputs)
            place.addOutputTransition(new Transition(output, false));
        return place;
    }

    @Override
    public Set<Place> provide() {
        WindowStatistics stats = WindowStatistics.of(log, proximity);

        // sequence places: successors and predecessors that pass the support and dependency thresholds
        Map<String, List<String>> successors = new TreeMap<>();
        Map<String, List<String>> predecessors = new TreeMap<>();
        Set<Place> places = new HashSet<>();
        for (Map.Entry<Pair, Long> entry : stats.follows.entrySet()) {
            String a = entry.getKey().first;
            String b = entry.getKey().second;
            if (isSequence(stats, a, b)) {
                places.add(place(Collections.singletonList(a), Collections.singletonList(b)));
                successors.computeIfAbsent(a, k -> new ArrayList<>()).add(b);
                predecessors.computeIfAbsent(b, k -> new ArrayList<>()).add(a);
            }
        }

        // choice places: two branches that rarely occur together after (split) or before (join) the same activity
        for (Map.Entry<String, List<String>> entry : successors.entrySet()) {
            String a = entry.getKey();
            for (Pair branches : pairs(entry.getValue())) {
                long both = stats.bothFollow.getOrDefault(new Triple(a, branches.first, branches.second), 0L);
                if (isChoice(both, stats.follows(a, branches.first), stats.follows(a, branches.second)))
                    places.add(place(Collections.singletonList(a), Arrays.asList(branches.first, branches.second)));
            }
        }
        for (Map.Entry<String, List<String>> entry : predecessors.entrySet()) {
            String d = entry.getKey();
            for (Pair branches : pairs(entry.getValue())) {
                long both = stats.bothPrecede.getOrDefault(new Triple(d, branches.first, branches.second), 0L);
                if (isChoice(both, stats.follows(branches.first, d), stats.follows(branches.second, d)))
                    places.add(place(Arrays.asList(branches.first, branches.second), Collections.singletonList(d)));
            }
        }
        return places;
    }

    private boolean isSequence(WindowStatistics stats, String a, String b) {
        long ab = stats.follows(a, b);
        if (ab == 0 || ab < minSupport * stats.total)
            return false;
        return dependency(stats.weightedFollows(a, b), stats.weightedFollows(b, a)) >= dependencyThreshold;
    }

    private boolean isChoice(long both, long first, long second) {
        return 1.0 * both / (first + second + 1) < xorThreshold;
    }

    /**
     * Window counts computed in a single pass over the windows of the log. Only non-zero counts are stored.
     */
    static class WindowStatistics {

        /**
         * W(a &gt;&gt; b) for a != b.
         */
        final Map<Pair, Long> follows = new HashMap<>();
        /**
         * D(a &gt;&gt; b) for a != b: like W(a &gt;&gt; b), but each window counts 1/d, where d is the distance from
         * the
         * closest a to a later b in the window.
         */
        final Map<Pair, Double> weightedFollows = new HashMap<>();
        /**
         * W(a &gt;&gt; b and a &gt;&gt; c), keyed by (a, b, c); the order of b and c does not matter.
         */
        final Map<Triple, Long> bothFollow = new HashMap<>();
        /**
         * W(b &gt;&gt; d and c &gt;&gt; d), keyed by (d, b, c); the order of b and c does not matter.
         */
        final Map<Triple, Long> bothPrecede = new HashMap<>();
        /**
         * N: the number of windows.
         */
        long total;

        static WindowStatistics of(EventLog log, int proximity) {
            WindowStatistics stats = new WindowStatistics();
            Map<String, Integer> firstPos = new TreeMap<>();
            Map<String, Integer> lastPos = new TreeMap<>();
            for (SlidingWindowInfo windowInfo : WindowBasedEventLog.getInstance(log, proximity)) {
                long weight = windowInfo.getWindowCount();
                stats.total += weight;

                firstPos.clear();
                lastPos.clear();
                List<Activity> window = windowInfo.getWindow();
                for (int i = 0; i < window.size(); i++) {
                    String label = window.get(i).getName();
                    firstPos.putIfAbsent(label, i);
                    lastPos.put(label, i);
                }
                // some a occurs before some b iff the first a is before the last b
                List<String> labels = new ArrayList<>(firstPos.keySet()); // sorted
                for (String a : labels) {
                    List<String> after = new ArrayList<>();
                    List<String> before = new ArrayList<>();
                    for (String b : labels) {
                        if (a.equals(b))
                            continue;
                        if (firstPos.get(a) < lastPos.get(b)) {
                            after.add(b);
                            stats.follows.merge(new Pair(a, b), weight, Long::sum);
                        }
                        if (firstPos.get(b) < lastPos.get(a))
                            before.add(b);
                    }
                    addPairs(stats.bothFollow, a, after, weight);
                    addPairs(stats.bothPrecede, a, before, weight);
                }

                // the closest a before b in the window decides how much the window counts for a before b
                Map<Pair, Integer> nearest = new HashMap<>();
                for (int i = 0; i < window.size(); i++)
                    for (int j = i + 1; j < window.size(); j++) {
                        String a = window.get(i).getName();
                        String b = window.get(j).getName();
                        if (!a.equals(b))
                            nearest.merge(new Pair(a, b), j - i, Math::min);
                    }
                for (Map.Entry<Pair, Integer> entry : nearest.entrySet())
                    stats.weightedFollows.merge(entry.getKey(), (double) weight / entry.getValue(), Double::sum);
            }
            return stats;
        }

        private static void addPairs(Map<Triple, Long> counts, String a, List<String> sortedLabels, long weight) {
            for (int i = 0; i < sortedLabels.size(); i++)
                for (int j = i + 1; j < sortedLabels.size(); j++)
                    counts.merge(new Triple(a, sortedLabels.get(i), sortedLabels.get(j)), weight, Long::sum);
        }

        long follows(String a, String b) {
            return follows.getOrDefault(new Pair(a, b), 0L);
        }

        double weightedFollows(String a, String b) {
            return weightedFollows.getOrDefault(new Pair(a, b), 0.0);
        }
    }

    static final class Pair {
        final String first;
        final String second;

        Pair(String first, String second) {
            this.first = first;
            this.second = second;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Pair))
                return false;
            Pair other = (Pair) o;
            return first.equals(other.first) && second.equals(other.second);
        }

        @Override
        public int hashCode() {
            return Objects.hash(first, second);
        }
    }

    /**
     * An activity together with an unordered pair of other activities: the two branches are stored in sorted order,
     * so (a, b, c) and (a, c, b) are the same key.
     */
    static final class Triple {
        final String anchor;
        final String first;
        final String second;

        Triple(String anchor, String b, String c) {
            this.anchor = anchor;
            boolean ordered = b.compareTo(c) <= 0;
            this.first = ordered ? b : c;
            this.second = ordered ? c : b;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Triple))
                return false;
            Triple other = (Triple) o;
            return anchor.equals(other.anchor) && first.equals(other.first) && second.equals(other.second);
        }

        @Override
        public int hashCode() {
            return Objects.hash(anchor, first, second);
        }
    }
}
