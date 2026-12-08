package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placechooser;

import org.processmining.placebasedlpmdiscovery.placechooser.LiftCoveragePlaceChooser;
import org.processmining.placebasedlpmdiscovery.placechooser.MainPlaceChooser;
import org.processmining.placebasedlpmdiscovery.placechooser.PlaceChooserFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The place choosers that can be chosen in the {@link PlaceChoicePlugin}.
 */
public enum PlaceChooserChoice {
    /**
     * {@link LiftCoveragePlaceChooser}: covers every activity, then as many events as possible, then fills by lift.
     */
    LIFT_COVERAGE("Lift and coverage (activities, then events, then lift)", "Lift and coverage"),
    /**
     * {@link MainPlaceChooser}: ranks the places structurally, by their number of transitions.
     */
    MAIN("Structural (transition count)", "Structural");

    private final String label;
    private final String shortName;

    PlaceChooserChoice(String label, String shortName) {
        this.label = label;
        this.shortName = shortName;
    }

    /**
     * Rounds to at most three decimals, e.g. 0.0010000000000000002 becomes 0.001.
     */
    private static String format(double value) {
        return BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /**
     * @return true if the chooser uses the proximity and the min support
     */
    public boolean isWindowBased() {
        return this == LIFT_COVERAGE;
    }

    /**
     * @return a short description of the chooser with the settings it uses, e.g. for the label of the result:
     * "Lift and coverage, limit 50, proximity 7, min support 0.001"
     */
    public String describe(PlaceChoicePluginParameters parameters) {
        StringBuilder description = new StringBuilder(shortName)
                .append(", limit ").append(parameters.getPlaceLimit());
        if (isWindowBased()) {
            description.append(", proximity ").append(parameters.getProximity())
                    .append(", min support ").append(format(parameters.getMinSupport()));
        }
        return description.toString();
    }

    public PlaceChooserFactory factory(PlaceChoicePluginParameters parameters) {
        switch (this) {
            case LIFT_COVERAGE:
                return PlaceChooserFactory.liftCoverage(parameters.getMinSupport());
            case MAIN:
                return PlaceChooserFactory.main();
            default:
                throw new IllegalStateException("Unsupported place chooser: " + this);
        }
    }

    @Override
    public String toString() {
        return label;
    }
}
