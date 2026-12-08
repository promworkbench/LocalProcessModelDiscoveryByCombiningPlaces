package org.processmining.placebasedlpmdiscovery.prom.plugins.exports;

import org.processmining.acceptingpetrinet.models.AcceptingPetriNet;
import org.processmining.contexts.uitopia.annotations.UIExportPlugin;
import org.processmining.framework.plugin.PluginContext;
import org.processmining.framework.plugin.annotations.Plugin;
import org.processmining.framework.plugin.annotations.PluginVariant;
import org.processmining.placebasedlpmdiscovery.lpmevaluation.undecided.Utils;
import org.processmining.placebasedlpmdiscovery.model.serializable.PlaceSet;
import org.processmining.placebasedlpmdiscovery.utils.PlaceUtils;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;

/**
 * Exports a set of places as one Petri net in a PNML file: one transition per activity, shared by all places that
 * contain it, and the initial tokens of the places as the initial marking, see
 * {@link PlaceUtils#toAcceptingPetriNet}. Importing the file back as places (e.g. with the Petri Net to Place Nets
 * converter) gives the same places.
 */
@Plugin(
        name = "Export set of places as a Petri net",
        returnLabels = {},
        returnTypes = {},
        parameterLabels = {"Set of places", "Filename"})
@UIExportPlugin(
        description = "Set of places as a Petri net (pnml) file",
        extension = "pnml")
public class PlaceSetPnmlExportPlugin {

    @PluginVariant(variantLabel = "Export set of places as a Petri net", requiredParameterLabels = {0, 1})
    public static void export(PluginContext context, PlaceSet placeSet, File file) throws IOException {
        AcceptingPetriNet apn = PlaceUtils.toAcceptingPetriNet(placeSet.getElements(), netName(file));
        try (OutputStream output = Files.newOutputStream(file.toPath())) {
            if (context == null)
                Utils.exportAcceptingPetriNetToOutputStream(apn, output);
            else
                Utils.exportAcceptingPetriNetToOutputStream(context, apn, output);
        }
    }

    private static String netName(File file) {
        String name = file.getName();
        return name.toLowerCase().endsWith(".pnml") ? name.substring(0, name.length() - ".pnml".length()) : name;
    }
}
