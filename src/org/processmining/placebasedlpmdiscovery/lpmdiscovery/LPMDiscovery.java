package org.processmining.placebasedlpmdiscovery.lpmdiscovery;

import org.deckfour.xes.model.XLog;
import org.processmining.lpms.discovery.DiscoveryParameters;
import org.processmining.lpms.discovery.lada.LADA;
import org.processmining.placebasedlpmdiscovery.model.discovery.LPMDiscoveryResult;
import org.processmining.placebasedlpmdiscovery.placechooser.PlaceChooserFactory;
import org.processmining.placebasedlpmdiscovery.prom.PlacesProvider;

public interface LPMDiscovery {

    static LPMDiscovery getInstance() {
        return placeBased();
    }

    static LPMDiscovery treeBased() { return new ProcessTreeBasedLPMDiscovery(); }

    static LPMDiscovery placeBased() {
        return new PlaceBasedLPMDiscovery(PlacesProvider::fromLog);
    }

    static LPMDiscovery placeBased(PlacesProvider placesProvider) {
        return new PlaceBasedLPMDiscovery((XLog log) -> placesProvider);
    }

    static LPMDiscovery placeBased(PlacesProvider placesProvider, int placeLimit) {
        return new PlaceBasedLPMDiscovery((XLog log) -> placesProvider, placeLimit);
    }

    /**
     * @param placesProvider      the provider of the candidate places
     * @param placeLimit          the maximal number of places used for the discovery
     * @param placeChooserFactory creates the chooser that selects at most placeLimit of the provided places
     */
    static LPMDiscovery placeBased(PlacesProvider placesProvider, int placeLimit,
                                   PlaceChooserFactory placeChooserFactory) {
        return new PlaceBasedLPMDiscovery((XLog log) -> placesProvider, placeLimit,
                DiscoveryParameters.Default.proximity, 2, placeChooserFactory);
    }

    static LPMDiscovery placeBased(PlacesProvider placesProvider, int placeLimit,
                                   PlaceChooserFactory placeChooserFactory, int concurrencyLimit) {
        return new PlaceBasedLPMDiscovery((XLog log) -> placesProvider, placeLimit,
                DiscoveryParameters.Default.proximity, concurrencyLimit, placeChooserFactory);
    }

    static LPMDiscovery placeBased(PlacesProvider placesProvider, int placeLimit, int concurrencyLimit) {
        return new PlaceBasedLPMDiscovery((XLog log) -> placesProvider, placeLimit, concurrencyLimit);
    }

    static LPMDiscovery ladaBased(int proximityLimit) {
        return new LADA(proximityLimit);
    }

    LPMDiscoveryResult from(XLog log);
}
