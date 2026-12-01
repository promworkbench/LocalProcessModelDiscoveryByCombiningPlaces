package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placesprovider;

import com.fluxicon.slickerbox.components.NiceDoubleSlider;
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
 * The configuration dialog of the {@link PlaceDiscoveryPlugin}. Only the settings used by the chosen provider are
 * shown: the thresholds only for the heuristic windows provider, the proximity for both window-based providers.
 */
public class PlaceDiscoveryConfigurationPanel extends ProMPropertiesPanel {

    private static final String TITLE = "Place Discovery";

    private final ProMComboBox<PlacesProviderChoice> providerComboBox;
    private final NiceIntegerSlider proximitySlider;
    private final NiceDoubleSlider dependencySlider;
    private final NiceDoubleSlider xorSlider;
    private final ProMTextField minSupportField;

    public PlaceDiscoveryConfigurationPanel(PlaceDiscoveryPluginParameters parameters) {
        super(TITLE);
        SlickerFactory factory = SlickerFactory.instance();

        providerComboBox = addComboBox("Places provider", PlacesProviderChoice.values());
        providerComboBox.setSelectedItem(parameters.getProvider());

        proximitySlider = factory.createNiceIntegerSlider("", 2, 20, parameters.getProximity(),
                NiceSlider.Orientation.HORIZONTAL);
        addProperty("Proximity (window size)", proximitySlider);

        dependencySlider = factory.createNiceDoubleSlider("", 0, 1, parameters.getDependencyThreshold(),
                NiceSlider.Orientation.HORIZONTAL);
        addProperty("Dependency threshold", dependencySlider);

        xorSlider = factory.createNiceDoubleSlider("", 0, 1, parameters.getXorThreshold(),
                NiceSlider.Orientation.HORIZONTAL);
        addProperty("XOR threshold", xorSlider);

        minSupportField = addTextField("Min support (fraction of windows)",
                String.valueOf(parameters.getMinSupport()));

        providerComboBox.addActionListener(e -> updateVisibility());
        updateVisibility();
    }

    /**
     * Shows or hides the whole row of a property: {@link #addProperty} wraps the label and the component in a row
     * panel and puts a vertical strut in front of every row but the first, which is hidden too so that no gaps are
     * left.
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
        PlacesProviderChoice choice = (PlacesProviderChoice) providerComboBox.getSelectedItem();
        boolean windowBased = choice != null && choice.isWindowBased();
        boolean heuristic = choice == PlacesProviderChoice.HEURISTIC_WINDOWS;
        setRowVisible(proximitySlider, windowBased);
        setRowVisible(dependencySlider, heuristic);
        setRowVisible(xorSlider, heuristic);
        setRowVisible(minSupportField, heuristic);
        revalidate();
        repaint();
    }

    /**
     * Writes the chosen settings into the parameters. Settings that are hidden for the chosen provider are neither
     * validated nor written, so the parameters keep their previous values for them.
     *
     * @throws IllegalArgumentException if the heuristic windows provider is chosen and the min support is not a
     *                                  number in [0, 1]
     */
    public void applyTo(PlaceDiscoveryPluginParameters parameters) {
        PlacesProviderChoice choice = (PlacesProviderChoice) providerComboBox.getSelectedItem();
        boolean heuristic = choice == PlacesProviderChoice.HEURISTIC_WINDOWS;
        double minSupport = heuristic ? parseMinSupport() : parameters.getMinSupport();

        parameters.setProvider(choice);
        if (choice != null && choice.isWindowBased()) {
            parameters.setProximity(proximitySlider.getValue());
        }
        if (heuristic) {
            parameters.setDependencyThreshold(dependencySlider.getValue());
            parameters.setXorThreshold(xorSlider.getValue());
            parameters.setMinSupport(minSupport);
        }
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
