package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placediscovery;

import com.fluxicon.slickerbox.components.NiceDoubleSlider;
import com.fluxicon.slickerbox.components.NiceIntegerSlider;
import com.fluxicon.slickerbox.components.NiceSlider;
import com.fluxicon.slickerbox.factory.SlickerFactory;
import org.processmining.framework.util.ui.widgets.ProMComboBox;
import org.processmining.framework.util.ui.widgets.ProMPropertiesPanel;
import org.processmining.framework.util.ui.widgets.ProMTextField;

/**
 * The configuration dialog of the {@link PlaceDiscoveryPlugin}. Only the settings used by the chosen provider are
 * enabled.
 */
public class PlaceDiscoveryPanel extends ProMPropertiesPanel {

    private static final String TITLE = "Place Discovery";

    private final ProMComboBox<PlacesProviderChoice> providerComboBox;
    private final NiceIntegerSlider proximitySlider;
    private final NiceDoubleSlider dependencySlider;
    private final NiceDoubleSlider xorSlider;
    private final ProMTextField minSupportField;

    public PlaceDiscoveryPanel(PlaceDiscoveryPluginParameters parameters) {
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

        providerComboBox.addActionListener(e -> updateEnabled());
        updateEnabled();
    }

    private void updateEnabled() {
        PlacesProviderChoice choice = (PlacesProviderChoice) providerComboBox.getSelectedItem();
        boolean windowBased = choice != null && choice.isWindowBased();
        boolean heuristic = choice == PlacesProviderChoice.HEURISTIC_WINDOWS;
        proximitySlider.setEnabled(windowBased);
        dependencySlider.setEnabled(heuristic);
        xorSlider.setEnabled(heuristic);
        minSupportField.setEnabled(heuristic);
    }

    /**
     * Writes the chosen settings into the parameters.
     *
     * @throws IllegalArgumentException if the min support is not a number in [0, 1]
     */
    public void applyTo(PlaceDiscoveryPluginParameters parameters) {
        double minSupport;
        try {
            minSupport = Double.parseDouble(minSupportField.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("The min support should be a number, but was '"
                    + minSupportField.getText() + "'.");
        }
        if (minSupport < 0 || minSupport > 1)
            throw new IllegalArgumentException("The min support should be in [0, 1], but was " + minSupport + ".");

        parameters.setProvider((PlacesProviderChoice) providerComboBox.getSelectedItem());
        parameters.setProximity(proximitySlider.getValue());
        parameters.setDependencyThreshold(dependencySlider.getValue());
        parameters.setXorThreshold(xorSlider.getValue());
        parameters.setMinSupport(minSupport);
    }
}
