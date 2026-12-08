package org.processmining.placebasedlpmdiscovery.prom;

import org.processmining.contexts.uitopia.UI;

/**
 * Development launcher: starts ProM like {@code org.processmining.contexts.uitopia.UI}, but first makes the plugins
 * findable when IntelliJ shortened the classpath into a manifest jar (see {@link DevClasspath}). Use it as the main
 * class of the ProM run configuration.
 */
public class ProMDevLauncher {

    public static void main(String[] args) throws Exception {
        DevClasspath.expandManifestClasspath();
        UI.main(args);
    }
}
