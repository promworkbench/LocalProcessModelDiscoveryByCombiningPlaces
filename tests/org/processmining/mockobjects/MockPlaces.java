package org.processmining.mockobjects;

import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.model.Transition;

public class MockPlaces {

    /**
     * Creates a sequence place with one visible input and one visible output transition.
     */
    public static Place getSequencePlace(String input, String output) {
        Place p = new Place();
        p.addInputTransition(new Transition(input, false));
        p.addOutputTransition(new Transition(output, false));
        return p;
    }

    public static Place getSequencePlace_ab() {
        return getSequencePlace("a", "b");
    }

    public static Place getSequencePlace_bc() {
        return getSequencePlace("b", "c");
    }

    public static Place getChoiceOutPlace() {
        Place p = new Place();
        p.addInputTransition(new Transition("a", false));
        p.addOutputTransition(new Transition("b", false));
        p.addOutputTransition(new Transition("c", false));
        return p;
    }

    public static Place getChoiceInPlace() {
        Place p = new Place();
        p.addInputTransition(new Transition("a", false));
        p.addInputTransition(new Transition("b", false));
        p.addOutputTransition(new Transition("c", false));
        return p;
    }

    public static Place getDoubleChoicePlace() {
        Place p = new Place();
        p.addInputTransition(new Transition("a", false));
        p.addInputTransition(new Transition("b", false));
        p.addOutputTransition(new Transition("c", false));
        p.addOutputTransition(new Transition("d", false));
        return p;
    }
}
