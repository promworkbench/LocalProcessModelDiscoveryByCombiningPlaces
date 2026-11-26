package org.processmining.placebasedlpmdiscovery.placechooser;

import org.deckfour.xes.model.XLog;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.placechooser.placepredicates.MostKArcsPlacePredicate;
import org.processmining.placebasedlpmdiscovery.placechooser.placepredicates.NonEmptyIOTransitionSetPlacePredicate;
import org.processmining.placebasedlpmdiscovery.placechooser.placepredicates.NonSelfLoopPlacePredicate;
import org.processmining.placebasedlpmdiscovery.placechooser.placetransformers.IncludedActivitiesPlaceTransformer;
import org.processmining.placebasedlpmdiscovery.placechooser.placetransformers.PassageUsagePlaceTransformer;
import org.processmining.placebasedlpmdiscovery.utils.LogUtils;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Base class for place choosers that first preprocess the places in the same way and then select among them.
 * Subclasses only decide how the preprocessed places are ranked and which of them are chosen, see
 * {@link #select(List, int)}.
 */
public abstract class AbstractPlaceChooser implements PlaceChooser {

    protected final XLog log;
    protected final PlaceChooserParameters parameters;

    protected AbstractPlaceChooser(XLog log, PlaceChooserParameters parameters) {
        this.log = log;
        this.parameters = parameters;
    }

    @Override
    public final Set<Place> choose(Set<Place> places, int count) {
        return select(preprocess(places), count);
    }

    /**
     * Selects at most count places from the preprocessed ones.
     *
     * @param candidates the preprocessed places, without duplicates
     * @param count      the maximal number of places to choose
     * @return the chosen places
     */
    protected abstract Set<Place> select(List<Place> candidates, int count);

    /**
     * Keeps only the chosen activities, removes the arcs that are never used within the follow relations limit, and
     * removes self-loop places, places with an empty input or output set, and places with more than 5 arcs.
     */
    private List<Place> preprocess(Set<Place> places) {
        return places.stream()
                .map(new IncludedActivitiesPlaceTransformer(parameters.getChosenActivities()))
                .map(new PassageUsagePlaceTransformer(LogUtils.getFollowRelations(log,
                        parameters.getFollowRelationsLimit()))) // TODO: this might be duplicate work, since the lefr
                // should already contain it
                .filter(new NonSelfLoopPlacePredicate())
                .filter(new NonEmptyIOTransitionSetPlacePredicate())
                .filter(new MostKArcsPlacePredicate(5))
                .distinct()
                .collect(Collectors.toList());
    }
}
