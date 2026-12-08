package org.processmining.placebasedlpmdiscovery.prom.plugins.imports;

import org.junit.Assert;
import org.junit.Test;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.serializable.PlaceSet;
import org.processmining.placebasedlpmdiscovery.prom.plugins.exports.PlaceSetPnmlExportPlugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class PlaceSetPnmlImportPluginTest {

    private static Map<String, Integer> tokensByPlace(Set<Place> places) {
        return places.stream().collect(Collectors.toMap(Place::getShortString, Place::getNumTokens));
    }

    @Test
    public void givenExportedPlaceSet_whenImport_thenSamePlacesWithTheirTokens() throws Exception {
        Place start = Place.from("| a");
        start.setNumTokens(2);
        Set<Place> places = Arrays.asList(Place.from("a | b, c"), Place.from("b, c | d"), Place.from("d |")).stream()
                .collect(Collectors.toSet());
        places.add(start);
        File file = File.createTempFile("places", ".pnml");
        file.deleteOnExit();
        PlaceSetPnmlExportPlugin.export(null, new PlaceSet(places), file);

        PlaceSet imported;
        try (InputStream input = new FileInputStream(file)) {
            imported = new PlaceSetPnmlImportPlugin().importFromStream(null, input, file.getName(), file.length());
        }

        Assert.assertEquals(tokensByPlace(places), tokensByPlace(imported.getElements()));
    }
}
