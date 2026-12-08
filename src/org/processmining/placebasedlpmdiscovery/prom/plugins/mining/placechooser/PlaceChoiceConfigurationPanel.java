package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placechooser;

import com.fluxicon.slickerbox.components.NiceIntegerSlider;
import com.fluxicon.slickerbox.components.NiceSlider;
import com.fluxicon.slickerbox.factory.SlickerFactory;
import org.processmining.framework.util.ui.widgets.ProMComboBox;
import org.processmining.framework.util.ui.widgets.ProMPropertiesPanel;
import org.processmining.framework.util.ui.widgets.ProMTextField;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;

/**
 * The configuration dialog of the {@link PlaceChoicePlugin}. The proximity and the min support are only shown for
 * the lift and coverage chooser.
 */
public class PlaceChoiceConfigurationPanel extends ProMPropertiesPanel {

    private static final String TITLE = "Place Choice";

    private final ProMComboBox<PlaceChooserChoice> chooserComboBox;
    private final ProMTextField placeLimitField;
    private final NiceIntegerSlider proximitySlider;
    private final ProMTextField minSupportField;

    public PlaceChoiceConfigurationPanel(PlaceChoicePluginParameters parameters) {
        super(TITLE);
        SlickerFactory factory = SlickerFactory.instance();

        chooserComboBox = addComboBox("Place chooser", PlaceChooserChoice.values());
        chooserComboBox.setSelectedItem(parameters.getChooser());

        placeLimitField = addTextField("Place limit", String.valueOf(parameters.getPlaceLimit()));

        proximitySlider = factory.createNiceIntegerSlider("", 2, 20, parameters.getProximity(),
                NiceSlider.Orientation.HORIZONTAL);
        addProperty("Proximity (window size)", proximitySlider);

        minSupportField = addTextField("Min support (fraction of windows)",
                String.valueOf(parameters.getMinSupport()));

        chooserComboBox.addActionListener(e -> updateVisibility());
        updateVisibility();
    }

    /**
     * Shows or hides the whole row of a property, including the vertical strut in front of it, see
     * {@code PlaceDiscoveryConfigurationPanel}.
     */
    private static void setRowVisible(JComponent component, boolean visible) {
        Container row = component.getParent();
        row.setVisible(visible);
        Container properties = row.getParent();
        int index = Arrays.asList(properties.getComponents()).indexOf(row);
        if (index > 0 && properties.getComponent(index - 1) instanceof Box.Filler) {
            properties.getComponent(index - 1).setVisible(visible);
        }
    }

    private void updateVisibility() {
        PlaceChooserChoice choice = (PlaceChooserChoice) chooserComboBox.getSelectedItem();
        boolean windowBased = choice != null && choice.isWindowBased();
        setRowVisible(proximitySlider, windowBased);
        setRowVisible(minSupportField, windowBased);
        revalidate();
        repaint();
    }

    /**
     * Writes the chosen settings into the parameters. Settings that are hidden for the chosen chooser are neither
     * validated nor written, so the parameters keep their previous values for them.
     *
     * @throws IllegalArgumentException if the place limit is not a positive integer, or if the lift and coverage
     *                                  chooser is chosen and the min support is not a number in [0, 1]
     */
    public void applyTo(PlaceChoicePluginParameters parameters) {
        PlaceChooserChoice choice = (PlaceChooserChoice) chooserComboBox.getSelectedItem();
        boolean windowBased = choice != null && choice.isWindowBased();
        int placeLimit = parsePlaceLimit();
        double minSupport = windowBased ? parseMinSupport() : parameters.getMinSupport();

        parameters.setChooser(choice);
        parameters.setPlaceLimit(placeLimit);
        if (windowBased) {
            parameters.setProximity(proximitySlider.getValue());
            parameters.setMinSupport(minSupport);
        }
    }

    private int parsePlaceLimit() {
        int placeLimit;
        try {
            placeLimit = Integer.parseInt(placeLimitField.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("The place limit should be an integer, but was '"
                    + placeLimitField.getText() + "'.");
        }
        if (placeLimit < 1)
            throw new IllegalArgumentException("The place limit should be at least 1, but was " + placeLimit + ".");
        return placeLimit;
    }

    private double parseMinSupport() {
        double minSupport;
        try {
            minSupport = Double.parseDouble(minSupportField.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("The min support should be a number, but was '"
                    + minSupportField.getText() + "'.");
        }
        if (minSupport < 0 || minSupport > 1)
            throw new IllegalArgumentException("The min support should be in [0, 1], but was " + minSupport + ".");
        return minSupport;
    }
}
