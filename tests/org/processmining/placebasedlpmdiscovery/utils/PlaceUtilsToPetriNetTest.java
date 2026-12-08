package org.processmining.placebasedlpmdiscovery.utils;

import org.junit.Assert;
import org.junit.Test;
import org.processmining.acceptingpetrinet.models.AcceptingPetriNet;
import org.processmining.models.graphbased.directed.petrinet.Petrinet;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.Transition;
import org.processmining.placebasedlpmdiscovery.model.serializable.PlaceSet;
import org.processmining.placebasedlpmdiscovery.prom.plugins.exports.PlaceSetPnmlExportPlugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

public class PlaceUtilsToPetriNetTest {

    private static Set<String> shortStrings(Collection<Place> places) {
        return places.stream().map(Place::getShortString).collect(Collectors.toSet());
    }

    @Test
    public void givenSequenceAndChoicePlaces_whenToPetriNet_thenOneTransitionPerLabelAndOnePlacePerPlace() {
        Set<Place> places = Arrays.asList("a | b", "a | b, c", "b, c | d").stream()
                .map(Place::from)
                .collect(Collectors.toSet());

        Petrinet net = PlaceUtils.toPetriNet(places, "net");

        Assert.assertEquals("net", net.getLabel());
        Assert.assertEquals(4, net.getTransitions().size());
        Assert.assertEquals(
                Arrays.asList("a", "b", "c", "d"),
                net.getTransitions().stream().map(t -> t.getLabel()).sorted().collect(Collectors.toList()));
        Assert.assertEquals(shortStrings(places),
                net.getPlaces().stream().map(p -> p.getLabel()).collect(Collectors.toSet()));
        Assert.assertEquals(2 + 3 + 3, net.getEdges().size());
    }

    @Test
    public void givenPlaces_whenToPetriNetAndBack_thenSamePlaces() {
        Set<Place> places = Arrays.asList("a | b", "a | b, c", "b, c | d", "d |", "| a").stream()
                .map(Place::from)
                .collect(Collectors.toSet());

        Set<Place> back = PlaceUtils.getPlacesFromPetriNet(PlaceUtils.toPetriNet(places, "net"));

        Assert.assertEquals(shortStrings(places), shortStrings(back));
    }

    @Test
    public void givenInvisibleTransition_whenToPetriNet_thenNetTransitionIsInvisible() {
        Place place = Place.from("a | b");
        place.addOutputTransition(new Transition("tau", true));

        Petrinet net = PlaceUtils.toPetriNet(Arrays.asList(place), "net");

        Assert.assertEquals(3, net.getTransitions().size());
        net.getTransitions().forEach(t -> Assert.assertEquals(t.getLabel().equals("tau"), t.isInvisible()));
    }

    @Test
    public void givenPlaceWithTokens_whenToAcceptingPetriNet_thenTokensInInitialMarking() {
        Place marked = Place.from("| a");
        marked.setNumTokens(2);
        Place unmarked = Place.from("a | b");

        AcceptingPetriNet apn = PlaceUtils.toAcceptingPetriNet(Arrays.asList(marked, unmarked), "net");

        Assert.assertEquals(2, apn.getInitialMarking().size());
        Assert.assertEquals(Collections.singleton("(| a)"),
                apn.getInitialMarking().baseSet().stream().map(p -> p.getLabel()).collect(Collectors.toSet()));
        Assert.assertTrue(apn.getFinalMarkings().isEmpty());
    }

    @Test
    public void givenPlaceSet_whenExportPnmlAndImport_thenSamePlacesAndMarking() throws Exception {
        Place marked = Place.from("| a");
        marked.setNumTokens(1);
        Set<Place> places = new HashSet<>(Arrays.asList(marked, Place.from("a | b, c"), Place.from("b, c | d")));
        File file = File.createTempFile("places", ".pnml");
        file.deleteOnExit();

        PlaceSetPnmlExportPlugin.export(null, new PlaceSet(places), file);

        AcceptingPetriNet imported;
        try (InputStream input = new FileInputStream(file)) {
            imported = PlaceUtils.extractAcceptingPetriNet(input, "imported");
        }
        Assert.assertEquals(shortStrings(places), shortStrings(PlaceUtils.getPlacesFromPetriNet(imported.getNet())));
        Assert.assertEquals(1, imported.getInitialMarking().size());
        Assert.assertEquals("(| a)", imported.getInitialMarking().baseSet().iterator().next().getLabel());
    }

    @Test
    public void givenNoPlaces_whenToPetriNet_thenEmptyNet() {
        Petrinet net = PlaceUtils.toPetriNet(Arrays.asList(), "net");

        Assert.assertTrue(net.getPlaces().isEmpty());
        Assert.assertTrue(net.getTransitions().isEmpty());
    }
}
