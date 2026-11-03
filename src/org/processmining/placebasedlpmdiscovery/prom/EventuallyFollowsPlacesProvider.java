package org.processmining.placebasedlpmdiscovery.prom;

import org.deckfour.xes.model.XLog;
import org.processmining.placebasedlpmdiscovery.analysis.analyzers.loganalyzer.LEFRMatrix;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.Transition;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * A PlacesProvider that creates one place (a | b) for each pair of activities a and b such that b eventually
 * follows a within the given proximity in at least one trace of the log, i.e., b occurs at most proximity - 1
 * events after a, so that both fit in a window of size proximity. Self-loop places (a | a) are not created.
 */
public class EventuallyFollowsPlacesProvider implements PlacesProvider {

    private final XLog log;
    private final int proximity;

    public EventuallyFollowsPlacesProvider(XLog log, int proximity) {
        if (proximity < 2) {
            throw new IllegalArgumentException("The proximity should be at least 2, but was " + proximity + ".");
        }
        this.log = log;
        this.proximity = proximity;
    }

    @Override
    public Set<Place> provide() {
        LEFRMatrix lefrMatrix = new LEFRMatrix(log, proximity);
        Map<String, Integer> nameIndexMap = lefrMatrix.getNameIndexMap();

        Set<Place> places = new HashSet<>();
        for (Map.Entry<String, Integer> from : nameIndexMap.entrySet()) {
            for (Map.Entry<String, Integer> to : nameIndexMap.entrySet()) {
                if (!from.getKey().equals(to.getKey()) && lefrMatrix.get(from.getValue(), to.getValue()) > 0) {
                    Place place = new Place();
                    place.addInputTransition(new Transition(from.getKey(), false));
                    place.addOutputTransition(new Transition(to.getKey(), false));
                    places.add(place);
                }
            }
        }
        return places;
    }
}
