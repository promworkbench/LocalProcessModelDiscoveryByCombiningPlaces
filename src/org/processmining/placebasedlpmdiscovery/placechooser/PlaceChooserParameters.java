package org.processmining.placebasedlpmdiscovery.placechooser;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

public class PlaceChooserParameters {

    private int placeLimit;
    private int averagePlaceDegree;
    private Set<String> chosenActivities;
    private int followRelationsLimit;
    private double coveredPassagesThreshold;
    private PlaceChooserFactory placeChooserFactory;

    public PlaceChooserParameters(Set<String> chosenActivities) {
        this.placeLimit = 50;
        this.averagePlaceDegree = Integer.MAX_VALUE;
        this.chosenActivities = chosenActivities;
        this.coveredPassagesThreshold = 0.3;
        this.followRelationsLimit = 7;
        this.placeChooserFactory = PlaceChooserFactory.liftCoverage();
    }

    /**
     * @return the factory of the place chooser that selects at most {@link #getPlaceLimit()} places for discovery
     */
    public PlaceChooserFactory getPlaceChooserFactory() {
        return placeChooserFactory;
    }

    public void setPlaceChooserFactory(PlaceChooserFactory placeChooserFactory) {
        if (placeChooserFactory == null)
            throw new IllegalArgumentException("The place chooser factory should not be null.");
        this.placeChooserFactory = placeChooserFactory;
    }

    public int getPlaceLimit() {
        return placeLimit;
    }

    public void setPlaceLimit(int placeLimit) {
        this.placeLimit = placeLimit;
    }

    public Set<String> getChosenActivities() {
        return chosenActivities;
    }

    public void setChosenActivities(Collection<String> chosenActivities) {
        this.chosenActivities = new HashSet<>(chosenActivities);
    }

    public int getFollowRelationsLimit() {
        return followRelationsLimit;
    }

    public void setFollowRelationsLimit(int followRelationsLimit) {
        this.followRelationsLimit = followRelationsLimit;
    }

    public double getCoveredPassagesThreshold() {
        return coveredPassagesThreshold;
    }

    public void setCoveredPassagesThreshold(double coveredPassagesThreshold) {
        this.coveredPassagesThreshold = coveredPassagesThreshold;
    }

    public int getAveragePlaceDegree() {
        return averagePlaceDegree;
    }

    public void setAveragePlaceDegree(int averagePlaceDegree) {
        this.averagePlaceDegree = averagePlaceDegree;
    }

    @Override
    public String toString() {
        return "PlaceChooserParameters{" +
                "placeLimit=" + placeLimit +
                ", averagePlaceDegree=" + averagePlaceDegree +
                ", chosenActivities=" + chosenActivities +
                ", followRelationsLimit=" + followRelationsLimit +
                ", coveredPassagesThreshold=" + coveredPassagesThreshold +
                '}';
    }
}
