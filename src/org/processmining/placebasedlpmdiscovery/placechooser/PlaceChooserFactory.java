package org.processmining.placebasedlpmdiscovery.placechooser;

import org.processmining.placebasedlpmdiscovery.analysis.analyzers.loganalyzer.LogAnalyzer;
import org.processmining.placebasedlpmdiscovery.model.logs.EventLog;

/**
 * Creates the {@link PlaceChooser} that the place-based LPM discovery uses to select the places it combines.
 * The discovery approach owns the place budget (see {@link PlaceChooserParameters#getPlaceLimit()}), and this factory
 * lets the caller decide how the places are selected within that budget, independently of the places provider.
 */
@FunctionalInterface
public interface PlaceChooserFactory {

    /**
     * @return a factory for the {@link MainPlaceChooser}, which ranks places structurally (the default)
     */
    static PlaceChooserFactory main() {
        return (log, parameters, proximity) -> new MainPlaceChooser(log.getOriginalLog(), parameters,
                new LogAnalyzer(log.getOriginalLog()).getLEFRMatrix(proximity));
    }

    /**
     * @return a factory for the {@link LiftCoveragePlaceChooser} with the default minimal support
     */
    static PlaceChooserFactory liftCoverage() {
        return liftCoverage(LiftCoveragePlaceChooser.DEFAULT_MIN_SUPPORT);
    }

    /**
     * @param minSupport the minimal fraction of windows in which a place has to be followed for it to be chosen
     * @return a factory for the {@link LiftCoveragePlaceChooser}
     */
    static PlaceChooserFactory liftCoverage(double minSupport) {
        return (log, parameters, proximity) -> new LiftCoveragePlaceChooser(log, parameters, proximity, minSupport);
    }

    /**
     * @param log        the event log the LPMs are discovered from
     * @param parameters the place chooser parameters
     * @param proximity  the LPM proximity, i.e., the maximal window size used in the discovery
     * @return the place chooser
     */
    PlaceChooser create(EventLog log, PlaceChooserParameters parameters, int proximity);
}
