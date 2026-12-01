package org.processmining.placebasedlpmdiscovery.prom.plugins.mining.placesprovider;

import org.deckfour.uitopia.api.event.TaskListener;
import org.deckfour.xes.extension.std.XConceptExtension;
import org.deckfour.xes.model.XLog;
import org.processmining.contexts.uitopia.UIPluginContext;
import org.processmining.contexts.uitopia.annotations.UITopiaVariant;
import org.processmining.framework.plugin.PluginContext;
import org.processmining.framework.plugin.annotations.Plugin;
import org.processmining.framework.plugin.annotations.PluginVariant;
import org.processmining.framework.providedobjects.ProvidedObjectDeletedException;
import org.processmining.framework.providedobjects.ProvidedObjectID;
import org.processmining.framework.providedobjects.ProvidedObjectManager;
import org.processmining.placebasedlpmdiscovery.model.serializable.PlaceSet;

import javax.swing.*;

@Plugin(
        name = "Discover Places for Local Process Models",
        parameterLabels = {"Log", "Parameters"},
        returnLabels = {"Set of places"},
        returnTypes = {PlaceSet.class},
        help = "Discovers a set of places from the log, using one of the available places providers. The places can "
                + "be given to the Local Process Models Discovery."
)
public class PlaceDiscoveryPlugin {

    @UITopiaVariant(
            affiliation = "RWTH - PADS",
            author = "Viki Peeva",
            email = "viki.peeva@rwth-aachen.de",
            uiLabel = "Discover Places for Local Process Models"
    )
    @PluginVariant(
            variantLabel = "Discover Places for Local Process Models",
            requiredParameterLabels = {0}
    )
    public static PlaceSet discover(UIPluginContext context, XLog log) {
        PlaceDiscoveryPluginParameters parameters = new PlaceDiscoveryPluginParameters();
        while (true) {
            PlaceDiscoveryConfigurationPanel panel = new PlaceDiscoveryConfigurationPanel(parameters);
            TaskListener.InteractionResult result = context.showConfiguration("Place Discovery", panel);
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
        return discover((PluginContext) context, log, parameters);
    }

    @PluginVariant(
            variantLabel = "Discover Places for Local Process Models",
            requiredParameterLabels = {0, 1}
    )
    public static PlaceSet discover(PluginContext context, XLog log, PlaceDiscoveryPluginParameters parameters) {
        PlaceSet places = new PlaceSet(parameters.getProvider().create(log, parameters).provide());
        try {
            context.getFutureResult(0).setLabel("Set of places discovered from " + logName(context, log) + " ("
                    + parameters.getProvider().describe(parameters) + ")");
        } catch (Throwable ignored) {
            // the label is only cosmetic, e.g. there is no future result when the plugin is called directly
        }
        return places;
    }

    /**
     * @return the name of the log in the ProM workspace (usually the file name), else its concept:name, else "log"
     */
    private static String logName(PluginContext context, XLog log) {
        ProvidedObjectManager manager = context.getProvidedObjectManager();
        for (ProvidedObjectID id : manager.getProvidedObjects()) {
            try {
                if (manager.getProvidedObjectObject(id, false) == log) {
                    return manager.getProvidedObjectLabel(id);
                }
            } catch (ProvidedObjectDeletedException ignored) {
                // deleted in the meantime, so it is not the log
            }
        }
        String name = XConceptExtension.instance().extractName(log);
        return name == null ? "log" : name;
    }
}
