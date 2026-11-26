package org.processmining.placebasedlpmdiscovery.prom;

import org.deckfour.xes.model.XLog;
import org.processmining.lpms.discovery.DiscoveryParameters;
import org.processmining.placebasedlpmdiscovery.model.Place;
import org.processmining.placebasedlpmdiscovery.prom.placediscovery.PlaceDiscoveryAlgorithmId;
import org.processmining.placebasedlpmdiscovery.prom.placediscovery.algorithms.PlaceDiscoveryAlgorithm;
import org.processmining.placebasedlpmdiscovery.prom.placediscovery.algorithms.PlaceDiscoveryAlgorithmFactory;
import org.processmining.placebasedlpmdiscovery.prom.placediscovery.parameters.*;

import java.util.Set;

public class FromLogPlacesProvider implements PlacesProvider {

    private final XLog log;
    private final PlaceDiscoveryAlgorithm<?, ?> algorithm;

    public FromLogPlacesProvider(XLog log, PlaceDiscoveryAlgorithm<?, ?> algorithm) {
        this.log = log;
        this.algorithm = algorithm;
    }

    /**
     * Creates a PlacesProvider that discovers places using the specified algorithm.
     * @param log the XLog to discover places from
     * @param algorithmId the algorithm to use for place discovery
     * @return a PlacesProvider that discovers places using the specified algorithm
     */
    public static PlacesProvider getInstance(XLog log, PlaceDiscoveryAlgorithmId algorithmId) {
        if (algorithmId == PlaceDiscoveryAlgorithmId.ESTMiner) {
            return est(log);
        } else if (algorithmId == PlaceDiscoveryAlgorithmId.SPECpp) {
            return specpp(log);
        } else if (algorithmId == PlaceDiscoveryAlgorithmId.HeuristicMiner) {
            return heuristicMiner(log);
        } else if (algorithmId == PlaceDiscoveryAlgorithmId.InductiveMiner) {
            return inductiveMiner(log);
        }
        throw new IllegalArgumentException("Unsupported PlaceDiscoveryAlgorithmId: " + algorithmId);
    }

    /**
     * Creates a PlacesProvider that discovers places using the specified parameters.
     * @param log the XLog to discover places from
     * @param placeDiscoveryParameters the parameters to use for place discovery
     * @return a PlacesProvider that discovers places using the specified parameters
     */
    public static PlacesProvider getInstance(XLog log, PlaceDiscoveryParameters placeDiscoveryParameters) {
        PlaceDiscoveryAlgorithmFactory factory = PlaceDiscoveryAlgorithmFactory.getInstance();
        return new FromLogPlacesProvider(log, placeDiscoveryParameters.getAlgorithm(factory));
    }

    @Override
    public Set<Place> provide() {
        return algorithm.getPlaces(this.log).getPlaces();
    }

    /**
     * Creates a PlacesProvider that discovers places using the recommended approach (heuristic windows).
     * @param log the XLog to discover places from
     * @return a PlacesProvider that discovers places using the recommended algorithm
     */
    public static PlacesProvider recommended(XLog log) {
        return heuristicWindows(log, DiscoveryParameters.Default.proximity);
    }

    /**
     * Creates a PlacesProvider that discovers places using the EST-Miner algorithm.
     * @param log the XLog to discover places from
     * @return a PlacesProvider that discovers places using the EST-Miner algorithm
     */
    public static PlacesProvider est(XLog log) {
        EstMinerPlaceDiscoveryParameters parameters = new EstMinerPlaceDiscoveryParameters();
        return getInstance(log, parameters);
    }

    /**
     * Creates a PlacesProvider that discovers places using the SPECpp algorithm.
     * @param log the XLog to discover places from
     * @return a PlacesProvider that discovers places using the SPECpp algorithm
     */
    public static PlacesProvider specpp(XLog log) {
        SPECppPlaceDiscoveryParameters parameters = new SPECppPlaceDiscoveryParameters();
        return getInstance(log, parameters);
    }

    /**
     * Creates a PlacesProvider that discovers places using the Heuristic Miner algorithm.
     * @param log the XLog to discover places from
     * @return a PlacesProvider that discovers places using the Heuristic Miner algorithm
     */
    public static PlacesProvider heuristicMiner(XLog log) {
        HeuristicMinerPlaceDiscoveryParameters parameters = new HeuristicMinerPlaceDiscoveryParameters();
        return getInstance(log, parameters);
    }

    /**
     * Creates a PlacesProvider that discovers places using the Inductive Miner algorithm.
     * @param log the XLog to discover places from
     * @return a PlacesProvider that discovers places using the Inductive Miner algorithm
     */
    public static PlacesProvider inductiveMiner(XLog log) {
        InductiveMinerPlaceDiscoveryParameters parameters = new InductiveMinerPlaceDiscoveryParameters();
        return getInstance(log, parameters);
    }

    /**
     * Creates a PlacesProvider that creates a place (a | b) for each pair of different activities a and b such that
     * b eventually follows a within the given proximity in the event log.
     *
     * @param log       the XLog to create places from
     * @param proximity the maximal window size in which b has to follow a
     * @return a PlacesProvider that creates places from the eventually-follows relation within the proximity
     */
    public static PlacesProvider eventuallyFollows(XLog log, int proximity) {
        return new EventuallyFollowsPlacesProvider(log, proximity);
    }

    /**
     * Creates a PlacesProvider that uses Heuristic-Miner-style dependency and XOR measures over the windows of the
     * log to create sequence places and choice places with two branches, see {@link HeuristicWindowPlacesProvider}.
     *
     * @param log       the XLog to create places from
     * @param proximity the window size
     * @return a PlacesProvider that creates sequence and choice places with the default thresholds
     */
    public static PlacesProvider heuristicWindows(XLog log, int proximity) {
        return new HeuristicWindowPlacesProvider(log, proximity);
    }
}
