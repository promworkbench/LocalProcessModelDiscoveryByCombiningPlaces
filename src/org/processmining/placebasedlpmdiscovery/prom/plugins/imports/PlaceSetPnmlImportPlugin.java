package org.processmining.placebasedlpmdiscovery.prom.plugins.imports;

import org.processmining.contexts.uitopia.annotations.UIImportPlugin;
import org.processmining.framework.abstractplugins.AbstractImportPlugin;
import org.processmining.framework.plugin.PluginContext;
import org.processmining.framework.plugin.annotations.Plugin;
import org.processmining.placebasedlpmdiscovery.model.serializable.PlaceSet;
import org.processmining.placebasedlpmdiscovery.prom.placediscovery.converters.place.PetriNetPlaceConverter;
import org.processmining.placebasedlpmdiscovery.utils.PlaceUtils;

import java.io.InputStream;

/**
 * Imports a set of places from a Petri net in a PNML file: every place of the net becomes one place, with the
 * transitions it is connected to and the tokens it has in the initial marking. It reads the files written by the
 * "Export set of places as a Petri net" plugin, but also any other PNML Petri net. Places of the net with the same
 * input and output transitions become one place.
 */
@Plugin(name = "Import Set of places from a pnml file", parameterLabels = {"Filename"},
        returnLabels = {"Set of places"}, returnTypes = {PlaceSet.class})
@UIImportPlugin(description = "Import set of places from a Petri net (pnml) file", extensions = {"pnml"})
public class PlaceSetPnmlImportPlugin extends AbstractImportPlugin {

    @Override
    protected PlaceSet importFromStream(PluginContext context, InputStream input, String filename,
                                        long fileSizeInBytes) throws Exception {
        try {
            context.getFutureResult(0).setLabel("Set of places imported from " + filename);
        } catch (final Throwable ignored) {
            // the label is only cosmetic, e.g. there is no future result when the plugin is called directly
        }
        return new PlaceSet(new PetriNetPlaceConverter(true)
                .convert(PlaceUtils.extractAcceptingPetriNet(input, filename)));
    }
}
