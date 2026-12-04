package org.processmining.placebasedlpmdiscovery.lpmevaluation.lpmevaluators.concrete;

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
import org.processmining.placebasedlpmdiscovery.lpmevaluation.results.concrete.PassageCoverageEvaluationResult;
import org.processmining.placebasedlpmdiscovery.model.LocalProcessModel;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.discovery.LPMDiscoveryResult;
import org.processmining.placebasedlpmdiscovery.prom.PlacesProvider;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Passage coverage is the fraction of the LPM's passages (input activity -> output activity pairs of its places)
 * that are used in the replay of a fitting window. A passage only counts as used when its input activity actually
 * produced the token consumed by its output activity.
 */
public class PassageCoverageCollectorTest {

    private static final double DELTA = 1e-9;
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

    /**
     * Discovers LPMs from the places {a, b} -> c and c -> d and returns the passage coverage of the LPM that
     * contains both.
     */
    private static PassageCoverageEvaluationResult discoverCoverageOfChoiceInThenD(XTrace... traces) {
        XLog log = FACTORY.createLog();
        log.addAll(Arrays.asList(traces));
        Set<Place> places = new HashSet<>(Arrays.asList(
                MockPlaces.getChoiceInPlace(),
                MockPlaces.getSequencePlace("c", "d")));

        LPMDiscoveryResult result = new PlaceBasedLPMDiscovery(l -> PlacesProvider.fromSet(places),
                100, 3, 1).from(log);

        LocalProcessModel lpm = result.getAllLPMs().stream()
                .filter(l -> l.getPlaces().size() == 2)
                .findFirst()
                .orElseThrow(() -> new AssertionError("The {a, b} -> c -> d LPM was not discovered"));
        return lpm.getAdditionalInfo().getEvaluationResult(
                StandardLPMEvaluationResultId.PassageCoverageEvaluationResult.name(),
                PassageCoverageEvaluationResult.class);
    }

    @Test
    public void givenBothInputsFeedC_whenDiscover_thenAllPassagesCovered() {
        // passages a -> c, b -> c, c -> d are all used
        PassageCoverageEvaluationResult coverage = discoverCoverageOfChoiceInThenD(
                trace("a", "c", "d"),
                trace("b", "c", "d"));

        Assert.assertEquals(1.0, coverage.getResult(), DELTA);
    }

    @Test
    public void givenOnlyAFeedsC_whenDiscover_thenPassageFromBNotCovered() {
        // b occurs in the log but never before c, so only a -> c and c -> d are used: 2 of 3 passages
        PassageCoverageEvaluationResult coverage = discoverCoverageOfChoiceInThenD(
                trace("a", "c", "d"),
                trace("b", "x"));

        Assert.assertEquals(2.0 / 3, coverage.getResult(), DELTA);
    }
}
