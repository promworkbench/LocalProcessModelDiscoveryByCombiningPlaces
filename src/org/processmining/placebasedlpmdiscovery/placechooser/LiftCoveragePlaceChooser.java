package org.processmining.placebasedlpmdiscovery.placechooser;

import org.processmining.eventlogs.window.WindowBasedEventLog;
import org.processmining.placebasedlpmdiscovery.lpmevaluation.logs.SlidingWindowInfo;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.Transition;
import org.processmining.placebasedlpmdiscovery.model.logs.EventLog;
import org.processmining.placebasedlpmdiscovery.model.logs.activities.Activity;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Chooses places by window-based lift, while first making sure that every activity is covered.
 * <p>
 * For a place (I | O) with visible input labels I and output labels O, and the sliding windows of size proximity
 * (the same windows the LPM evaluation uses, see {@link WindowBasedEventLog}):
 * <ul>
 *     <li>W(I) is the number of windows containing some activity in I, and W(O) analogously;</li>
 *     <li>W(I &gt;&gt; O), the support, is the number of windows in which some activity in I occurs before some
 *     activity in O;</li>
 *     <li>lift(I | O) = P(I &gt;&gt; O) / (P(I) * P(O)) = W(I &gt;&gt; O) * N / (W(I) * W(O)), with N the
 *     total number of windows.</li>
 * </ul>
 * The inputs and the outputs are each treated as one merged event, so that a choice place (a | b, c) is not favoured
 * over the sequence places (a | b) and (a | c) only because it has more activities.
 * <p>
 * Selection, within the given count:
 * <ol>
 *     <li>places whose support is below minSupport * N are dropped;</li>
 *     <li>activity coverage: for each activity, the place with the highest lift that contains it is chosen;</li>
 *     <li>role coverage: for each activity, the place with the highest lift that has it as input, and the one that
 *     has it as output, are chosen;</li>
 *     <li>the rest of the budget is filled with the remaining places in descending order of lift;</li>
 *     <li>places that can not be scored (no visible input or output) come last.</li>
 * </ol>
 * Before ranking, the places go through the preprocessing of the {@link AbstractPlaceChooser}.
 */
public class LiftCoveragePlaceChooser extends AbstractPlaceChooser {

    public static final double DEFAULT_MIN_SUPPORT = 0.001;

    private final EventLog eventLog;
    private final int proximity;
    private final double minSupport;

    public LiftCoveragePlaceChooser(EventLog eventLog, PlaceChooserParameters parameters, int proximity,
                                    double minSupport) {
        super(eventLog.getOriginalLog(), parameters);
        if (proximity < 1)
            throw new IllegalArgumentException("The proximity should be at least 1, but was " + proximity + ".");
        if (minSupport < 0 || minSupport > 1)
            throw new IllegalArgumentException("The minimal support should be in [0, 1], but was " + minSupport + ".");
        this.eventLog = eventLog;
        this.proximity = proximity;
        this.minSupport = minSupport;
    }

    /**
     * Selects the places from the scored ones, as described in the class documentation.
     */
    static Set<Place> selectScored(List<ScoredPlace> scoredPlaces, int count, double minSupport) {
        if (count <= 0)
            return new HashSet<>();

        long total = scoredPlaces.isEmpty() ? 0 : scoredPlaces.get(0).total;
        List<ScoredPlace> ranked = new ArrayList<>();
        List<ScoredPlace> unscorable = new ArrayList<>();
        for (ScoredPlace sp : scoredPlaces) {
            if (!sp.isScorable())
                unscorable.add(sp);
            else if (sp.support > 0 && sp.support >= minSupport * total)
                ranked.add(sp);
        }
        ranked.sort(ScoredPlace.BY_LIFT);
        unscorable.sort(Comparator.comparing(sp -> sp.place.getShortString()));

        // ranked is sorted by lift, so in each tier the first place that covers something wins, and if a tier
        // exceeds the budget its best places are kept
        Set<Place> chosen = new LinkedHashSet<>();
        // tier 1: every activity in at least one place
        Set<String> covered = new HashSet<>();
        for (ScoredPlace sp : ranked) {
            boolean covers = false;
            for (String label : sp.inputs)
                covers |= covered.add(label);
            for (String label : sp.outputs)
                covers |= covered.add(label);
            if (covers && !add(chosen, sp.place, count))
                return chosen;
        }
        // tier 2: every activity both as input and as output
        Set<String> coveredAsInput = new HashSet<>();
        Set<String> coveredAsOutput = new HashSet<>();
        for (ScoredPlace sp : ranked) {
            boolean covers = false;
            for (String label : sp.inputs)
                covers |= coveredAsInput.add(label);
            for (String label : sp.outputs)
                covers |= coveredAsOutput.add(label);
            if (covers && !add(chosen, sp.place, count))
                return chosen;
        }
        // tier 3: the rest by lift, then the places that can not be scored
        for (ScoredPlace sp : ranked) {
            if (!add(chosen, sp.place, count))
                return chosen;
        }
        for (ScoredPlace sp : unscorable) {
            if (!add(chosen, sp.place, count))
                return chosen;
        }
        return chosen;
    }

    /**
     * Adds the place if the budget allows it.
     *
     * @return false if the budget was already used up
     */
    private static boolean add(Set<Place> chosen, Place place, int count) {
        if (chosen.size() >= count)
            return false;
        chosen.add(place);
        return true;
    }

    @Override
    protected Set<Place> select(List<Place> candidates, int count) {
        return selectScored(score(candidates), count, minSupport);
    }

    /**
     * Computes W(I), W(O), W(I &gt;&gt; O) and N for every place in a single pass over the windows.
     */
    List<ScoredPlace> score(Collection<Place> places) {
        List<ScoredPlace> scored = places.stream()
                .map(ScoredPlace::new)
                .collect(Collectors.toList());

        // index the places by the labels of their inputs and outputs
        Map<String, List<ScoredPlace>> byInput = new HashMap<>();
        Map<String, List<ScoredPlace>> byOutput = new HashMap<>();
        for (ScoredPlace sp : scored) {
            for (String label : sp.inputs)
                byInput.computeIfAbsent(label, k -> new ArrayList<>()).add(sp);
            for (String label : sp.outputs)
                byOutput.computeIfAbsent(label, k -> new ArrayList<>()).add(sp);
        }

        long total = 0;
        int windowId = 0;
        Map<String, Integer> firstPos = new HashMap<>();
        Map<String, Integer> lastPos = new HashMap<>();
        for (SlidingWindowInfo windowInfo : WindowBasedEventLog.getInstance(eventLog, proximity)) {
            windowId++;
            int weight = windowInfo.getWindowCount();
            total += weight;

            firstPos.clear();
            lastPos.clear();
            List<Activity> window = windowInfo.getWindow();
            for (int i = 0; i < window.size(); i++) {
                String label = window.get(i).getName();
                firstPos.putIfAbsent(label, i);
                lastPos.put(label, i);
            }

            // places with an input in the window: update W(I), and track the earliest input position
            for (String label : firstPos.keySet()) {
                for (ScoredPlace sp : byInput.getOrDefault(label, Collections.emptyList())) {
                    if (sp.inputWindowId != windowId) {
                        sp.inputWindowId = windowId;
                        sp.inputWindows += weight;
                        sp.earliestInput = Integer.MAX_VALUE;
                    }
                    sp.earliestInput = Math.min(sp.earliestInput, firstPos.get(label));
                }
            }
            // places with an output in the window: update W(O), and track the latest output position
            for (String label : lastPos.keySet()) {
                for (ScoredPlace sp : byOutput.getOrDefault(label, Collections.emptyList())) {
                    if (sp.outputWindowId != windowId) {
                        sp.outputWindowId = windowId;
                        sp.outputWindows += weight;
                        sp.latestOutput = Integer.MIN_VALUE;
                    }
                    sp.latestOutput = Math.max(sp.latestOutput, lastPos.get(label));
                }
            }
            // support: some input occurs before some output, i.e., the earliest input is before the latest output
            for (String label : lastPos.keySet()) {
                for (ScoredPlace sp : byOutput.getOrDefault(label, Collections.emptyList())) {
                    if (sp.supportWindowId != windowId && sp.inputWindowId == windowId
                            && sp.earliestInput < sp.latestOutput) {
                        sp.supportWindowId = windowId;
                        sp.support += weight;
                    }
                }
            }
        }

        for (ScoredPlace sp : scored)
            sp.total = total;
        return scored;
    }

    /**
     * A place together with its window counts. The window ids and positions are bookkeeping for the single pass.
     */
    static class ScoredPlace {

        static final Comparator<ScoredPlace> BY_LIFT = Comparator
                .comparingDouble(ScoredPlace::getLift).reversed()
                .thenComparing(Comparator.comparingLong((ScoredPlace sp) -> sp.support).reversed())
                .thenComparing(sp -> sp.place.getShortString());

        final Place place;
        final Set<String> inputs;
        final Set<String> outputs;

        long total;
        long inputWindows;
        long outputWindows;
        long support;

        private int inputWindowId;
        private int outputWindowId;
        private int supportWindowId;
        private int earliestInput;
        private int latestOutput;

        ScoredPlace(Place place) {
            this.place = place;
            this.inputs = visibleLabels(place.getInputTransitions());
            this.outputs = visibleLabels(place.getOutputTransitions());
        }

        private static Set<String> visibleLabels(Set<Transition> transitions) {
            return transitions.stream()
                    .filter(t -> !t.isInvisible())
                    .map(Transition::getLabel)
                    .collect(Collectors.toCollection(TreeSet::new));
        }

        boolean isScorable() {
            return !inputs.isEmpty() && !outputs.isEmpty();
        }

        /**
         * @return the lift, or -1 if it can not be computed
         */
        double getLift() {
            if (!isScorable() || total == 0 || inputWindows == 0 || outputWindows == 0)
                return -1;
            return (double) support * total / ((double) inputWindows * outputWindows);
        }
    }
}
