package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placediscovery;

import org.deckfour.xes.model.XLog;
import org.processmining.placebasedlpmdiscovery.model.logs.XLogWrapper;
import org.processmining.placebasedlpmdiscovery.prom.FromLogPlacesProvider;
import org.processmining.placebasedlpmdiscovery.prom.HeuristicWindowPlacesProvider;
import org.processmining.placebasedlpmdiscovery.prom.PlacesProvider;

/**
 * The places providers that can be chosen in the {@link PlaceDiscoveryPlugin}.
 */
public enum PlacesProviderChoice {
    HEURISTIC_WINDOWS("Heuristic windows (sequence and choice places)", true),
    EVENTUALLY_FOLLOWS("Eventually follows (all sequence places)", true),
    EST_MINER("EST-Miner", false),
    SPECPP("SPECpp", false),
    HEURISTIC_MINER("Heuristic Miner", false),
    INDUCTIVE_MINER("Inductive Miner", false);

    private final String label;
    private final boolean windowBased;

    PlacesProviderChoice(String label, boolean windowBased) {
        this.label = label;
        this.windowBased = windowBased;
    }

    /**
     * @return true if the provider uses the proximity, false if it runs a process discovery algorithm with its
     * default parameters
     */
    public boolean isWindowBased() {
        return windowBased;
    }

    public PlacesProvider create(XLog log, PlaceDiscoveryPluginParameters parameters) {
        switch (this) {
            case HEURISTIC_WINDOWS:
                return new HeuristicWindowPlacesProvider(new XLogWrapper(log), parameters.getProximity(),
                        parameters.getDependencyThreshold(), parameters.getXorThreshold(),
                        parameters.getMinSupport());
            case EVENTUALLY_FOLLOWS:
                return FromLogPlacesProvider.eventuallyFollows(log, parameters.getProximity());
            case EST_MINER:
                return FromLogPlacesProvider.est(log);
            case SPECPP:
                return FromLogPlacesProvider.specpp(log);
            case HEURISTIC_MINER:
                return FromLogPlacesProvider.heuristicMiner(log);
            case INDUCTIVE_MINER:
                return FromLogPlacesProvider.inductiveMiner(log);
            default:
                throw new IllegalStateException("Unsupported places provider: " + this);
        }
    }

    @Override
    public String toString() {
        return label;
    }
}
