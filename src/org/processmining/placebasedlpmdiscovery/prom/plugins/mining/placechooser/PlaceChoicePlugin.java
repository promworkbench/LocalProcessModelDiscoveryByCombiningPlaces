package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placechooser;

import org.deckfour.uitopia.api.event.TaskListener;
import org.deckfour.xes.model.XLog;
import org.processmining.contexts.uitopia.UIPluginContext;
import org.processmining.contexts.uitopia.annotations.UITopiaVariant;
import org.processmining.framework.plugin.PluginContext;
import org.processmining.framework.plugin.annotations.Plugin;
import org.processmining.framework.plugin.annotations.PluginVariant;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.logs.EventLog;
import org.processmining.placebasedlpmdiscovery.model.logs.XLogWrapper;
import org.processmining.placebasedlpmdiscovery.model.logs.activities.Activity;
import org.processmining.placebasedlpmdiscovery.model.serializable.PlaceSet;
import org.processmining.placebasedlpmdiscovery.placechooser.PlaceChooser;
import org.processmining.placebasedlpmdiscovery.placechooser.PlaceChooserParameters;

import javax.swing.*;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Chooses at most a given number of places from a set of places, with the same place chooser the Local Process
 * Models Discovery uses for its place limit. Before choosing, the places are preprocessed like in the discovery: arcs
 * that are never used are removed, and self-loop places, places with an empty input or output set and places with
 * more than 5 arcs are dropped. So the chosen places can differ from the given ones.
 */
@Plugin(
        name = "Choose Places for Local Process Models",
        parameterLabels = {"Log", "Set of places", "Parameters"},
        returnLabels = {"Set of places"},
        returnTypes = {PlaceSet.class},
        help = "Chooses at most a given number of places from a set of places, either by lift and coverage or "
                + "structurally (by transition count), as the Local Process Models Discovery does for its place limit."
)
public class PlaceChoicePlugin {

    @UITopiaVariant(
            affiliation = "RWTH - PADS",
            author = "Viki Peeva",
            email = "viki.peeva@rwth-aachen.de",
            uiLabel = "Choose Places for Local Process Models"
    )
    @PluginVariant(
            variantLabel = "Choose Places for Local Process Models",
            requiredParameterLabels = {0, 1}
    )
    public static PlaceSet choose(UIPluginContext context, XLog log, PlaceSet places) {
        PlaceChoicePluginParameters parameters = new PlaceChoicePluginParameters();
        while (true) {
            PlaceChoiceConfigurationPanel panel = new PlaceChoiceConfigurationPanel(parameters);
            TaskListener.InteractionResult result = context.showConfiguration("Place Choice", panel);
            // the single-page configuration dialog returns CONTINUE (not FINISHED) when the user confirms
            if (result == TaskListener.InteractionResult.CANCEL) {
                context.getFutureResult(0).cancel(true);
                return null;
            }
            try {
                panel.applyTo(parameters);
                break;
            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Invalid parameters",
                        JOptionPane.ERROR_MESSAGE);
            }
        }
        return choose((PluginContext) context, log, places, parameters);
    }

    @PluginVariant(
            variantLabel = "Choose Places for Local Process Models",
            requiredParameterLabels = {0, 1, 2}
    )
    public static PlaceSet choose(PluginContext context, XLog log, PlaceSet places,
                                  PlaceChoicePluginParameters parameters) {
        EventLog eventLog = new XLogWrapper(log);
        PlaceChooserParameters chooserParameters = new PlaceChooserParameters(
                eventLog.getActivities().stream().map(Activity::getName).collect(Collectors.toSet()));
        chooserParameters.setPlaceLimit(parameters.getPlaceLimit());
        PlaceChooser chooser = parameters.getChooser().factory(parameters)
                .create(eventLog, chooserParameters, parameters.getProximity());
        Set<Place> chosen = chooser.choose(places.getElements(), parameters.getPlaceLimit());

        try {
            context.getFutureResult(0).setLabel(chosen.size() + " of " + places.getElements().size()
                    + " places chosen (" + parameters.getChooser().describe(parameters) + ")");
        } catch (Throwable ignored) {
            // the label is only cosmetic, e.g. there is no future result when the plugin is called directly
        }
        return new PlaceSet(chosen);
    }
}
