package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placesprovider;

import org.deckfour.xes.model.XLog;
import org.processmining.placebasedlpmdiscovery.model.logs.XLogWrapper;
import org.processmining.placebasedlpmdiscovery.prom.FromLogPlacesProvider;
import org.processmining.placebasedlpmdiscovery.prom.HeuristicWindowPlacesProvider;
import org.processmining.placebasedlpmdiscovery.prom.PlacesProvider;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The places providers that can be chosen in the {@link PlaceDiscoveryPlugin}.
 */
public enum PlacesProviderChoice {
    HEURISTIC_WINDOWS("Heuristic windows (sequence and choice places)", "Heuristic windows", true),
    EVENTUALLY_FOLLOWS("Eventually follows (all sequence places)", "Eventually follows", true),
    SPECPP("SPECpp", "SPECpp", false);

    private final String label;
    private final String shortName;
    private final boolean windowBased;

    PlacesProviderChoice(String label, String shortName, boolean windowBased) {
        this.label = label;
        this.shortName = shortName;
        this.windowBased = windowBased;
    }

    /**
     * Rounds to at most three decimals, e.g. slider values like 0.9000000000000001 become 0.9.
     */
    private static String format(double value) {
        return BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /**
     * @return a short description of the provider with the settings it uses, e.g. for the label of the result:
     * "Heuristic windows, proximity 10, dependency 0.9, XOR 0.1, min support 0.01"
     */
    public String describe(PlaceDiscoveryPluginParameters parameters) {
        StringBuilder description = new StringBuilder(shortName);
        if (windowBased) {
            description.append(", proximity ").append(parameters.getProximity());
        }
        if (this == HEURISTIC_WINDOWS) {
            description.append(", dependency ").append(format(parameters.getDependencyThreshold()))
                    .append(", XOR ").append(format(parameters.getXorThreshold()))
                    .append(", min support ").append(format(parameters.getMinSupport()));
        }
        return description.toString();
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
            case SPECPP:
                return FromLogPlacesProvider.specpp(log);
            default:
                throw new IllegalStateException("Unsupported places provider: " + this);
        }
    }

    @Override
    public String toString() {
        return label;
    }
}
