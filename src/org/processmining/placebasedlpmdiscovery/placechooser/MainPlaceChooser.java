package org.processmining.placebasedlpmdiscovery.placechooser;

import org.deckfour.xes.model.XLog;
import org.processmining.placebasedlpmdiscovery.analysis.analyzers.loganalyzer.LEFRMatrix;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.placechooser.placerankconverters.RankedPlace;
import org.processmining.placebasedlpmdiscovery.placechooser.placerankconverters.RankedPlaceComparator;
import org.processmining.placebasedlpmdiscovery.placechooser.placerankconverters.TransitionCountPlaceRankConverter;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class MainPlaceChooser extends AbstractPlaceChooser {

    /**
     * Limited eventually follow relation
     */
    private LEFRMatrix lefr;

    public MainPlaceChooser(XLog log, PlaceChooserParameters placeChooserParameters, LEFRMatrix lefr) {
        super(log, placeChooserParameters);

        this.lefr = lefr; // TODO: what happens with information that are needed by the filters, transformers, rankers and so on.
    }

    @Override
    protected Set<Place> select(List<Place> candidates, int count) {
        return candidates.stream()
                .map(p -> new RankedPlace(p, new TransitionCountPlaceRankConverter().convert(p) /*, new TotalPassageCoveragePlaceRankConverter(lefr).convert(p) */))
                .sorted(new RankedPlaceComparator())
                .map(RankedPlace::getPlace)
                .limit(count)
                .collect(Collectors.toSet());
    }
}
