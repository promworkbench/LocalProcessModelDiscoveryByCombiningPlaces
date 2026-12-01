package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placesprovider;

import org.processmining.lpms.discovery.DiscoveryParameters;
import org.processmining.placebasedlpmdiscovery.prom.HeuristicWindowPlacesProvider;

/**
 * The parameters of the {@link PlaceDiscoveryPlugin}. The proximity is used by the window-based providers, and the
 * thresholds only by the heuristic windows provider.
 */
public class PlaceDiscoveryPluginParameters {

    private PlacesProviderChoice provider = PlacesProviderChoice.HEURISTIC_WINDOWS;
    private int proximity = DiscoveryParameters.Default.proximity;
    private double dependencyThreshold = HeuristicWindowPlacesProvider.DEFAULT_DEPENDENCY_THRESHOLD;
    private double xorThreshold = HeuristicWindowPlacesProvider.DEFAULT_XOR_THRESHOLD;
    private double minSupport = HeuristicWindowPlacesProvider.DEFAULT_MIN_SUPPORT;

    public PlacesProviderChoice getProvider() {
        return provider;
    }

    public void setProvider(PlacesProviderChoice provider) {
        this.provider = provider;
    }

    public int getProximity() {
        return proximity;
    }

    public void setProximity(int proximity) {
        this.proximity = proximity;
    }

    public double getDependencyThreshold() {
        return dependencyThreshold;
    }

    public void setDependencyThreshold(double dependencyThreshold) {
        this.dependencyThreshold = dependencyThreshold;
    }

    public double getXorThreshold() {
        return xorThreshold;
    }

    public void setXorThreshold(double xorThreshold) {
        this.xorThreshold = xorThreshold;
    }

    public double getMinSupport() {
        return minSupport;
    }

    public void setMinSupport(double minSupport) {
        this.minSupport = minSupport;
    }
}
