package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placechooser;

import org.processmining.lpms.discovery.DiscoveryParameters;
import org.processmining.placebasedlpmdiscovery.placechooser.LiftCoveragePlaceChooser;

/**
 * The parameters of the {@link PlaceChoicePlugin}. The proximity and the min support are only used by the lift and
 * coverage chooser.
 */
public class PlaceChoicePluginParameters {

    private PlaceChooserChoice chooser = PlaceChooserChoice.LIFT_COVERAGE;
    private int placeLimit = 50;
    private int proximity = DiscoveryParameters.Default.proximity;
    private double minSupport = LiftCoveragePlaceChooser.DEFAULT_MIN_SUPPORT;

    public PlaceChooserChoice getChooser() {
        return chooser;
    }

    public void setChooser(PlaceChooserChoice chooser) {
        this.chooser = chooser;
    }

    public int getPlaceLimit() {
        return placeLimit;
    }

    public void setPlaceLimit(int placeLimit) {
        this.placeLimit = placeLimit;
    }

    public int getProximity() {
        return proximity;
    }

    public void setProximity(int proximity) {
        this.proximity = proximity;
    }

    public double getMinSupport() {
        return minSupport;
    }

    public void setMinSupport(double minSupport) {
        this.minSupport = minSupport;
    }
}
