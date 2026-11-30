package org.processmining.placebasedlpmdiscovery.prom;

import org.deckfour.uitopia.api.model.Resource;
import org.deckfour.uitopia.ui.UITopiaController;
import org.deckfour.xes.in.XUniversalParser;
import org.deckfour.xes.model.XLog;
import org.processmining.contexts.uitopia.UIContext;
import org.processmining.contexts.uitopia.UIPluginContext;
import org.processmining.framework.boot.Boot;
import org.processmining.framework.plugin.annotations.Bootable;
import org.processmining.framework.plugin.annotations.Plugin;
import org.processmining.framework.util.CommandLineArgumentList;
import org.processmining.placebasedlpmdiscovery.lpmdiscovery.algorithms.inputs.StandardLPMDiscoveryInput;
import org.processmining.placebasedlpmdiscovery.model.discovery.LPMDiscoveryResult;
import org.processmining.placebasedlpmdiscovery.model.exporting.importers.ImporterFactory;
import org.processmining.placebasedlpmdiscovery.model.exporting.importers.ZipLPMImporter;
import org.processmining.placebasedlpmdiscovery.model.logs.XLogWrapper;

import javax.swing.*;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Development launcher: starts ProM like {@code org.processmining.contexts.uitopia.UI} and adds the files given as
 * program arguments to the workspace: json and zip files as LPM sets, anything else as an event log. If a log is
 * given, the last one is set as the input of every LPM set, as if the LPMs had been discovered on it, so that the
 * LPM Discovery Result view shows everything that needs the log (grouping, context, ...). It then opens the view of
 * the last LPM set. Without arguments, it uses {@link #DEFAULT_ARGS}.
 * <p>
 * Only json LPM sets keep the collector results (e.g. the event attributes shown in the LPM context panel); zip sets
 * only have the Petri nets and scores.
 */
public class LPMSetDevLauncher {

    /**
     * Used when no program arguments are given; relative to the working directory (the project root).
     */
    private static final List<String> DEFAULT_ARGS = Arrays.asList(
            "data/lpms/bpi2012_res10939.json",
            "data/logs/bpi2012_res10939.xes");

    public static void main(String[] args) throws Exception {
        Boot.boot(LPMSetDevLauncher.class, UIPluginContext.class, args);
    }

    private static LPMDiscoveryResult loadLPMs(File file, XLog log, UIPluginContext pluginContext) throws Exception {
        System.out.println("Reading LPMs from " + file);
        LPMDiscoveryResult result;
        try (InputStream input = new FileInputStream(file)) {
            if (file.getName().toLowerCase().endsWith(".zip")) {
                ZipLPMImporter importer = new ZipLPMImporter();
                result = importer.read(input, file.getName());
                for (String warning : importer.getWarnings()) {
                    System.err.println(warning);
                }
            } else {
                result = ImporterFactory.createLPMDiscoveryResultJsonImporter().read(LPMDiscoveryResult.class, input);
            }
        }
        if (log != null) {
            result.setInput(new StandardLPMDiscoveryInput(new XLogWrapper(log), null));
        }
        pluginContext.getProvidedObjectManager().createProvidedObject(
                "LPMs " + file.getName() + " (" + result.getAllLPMs().size() + ")",
                result, LPMDiscoveryResult.class, pluginContext);
        return result;
    }

    private static XLog loadLog(File file, UIPluginContext pluginContext) throws Exception {
        System.out.println("Reading log from " + file);
        XLog log = new XUniversalParser().parse(file).iterator().next();
        pluginContext.getProvidedObjectManager().createProvidedObject(file.getName(), log, XLog.class, pluginContext);
        return log;
    }

    /**
     * The workspace learns about new objects asynchronously, so wait for the resource of the object.
     */
    private static Resource resource(Object object, UIContext context) throws InterruptedException {
        for (int attempt = 0; attempt < 100; attempt++) {
            Resource resource = context.getResourceManager().getResourceForInstance(object);
            if (resource != null) {
                return resource;
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("Object did not appear in the workspace: " + object);
    }

    @Plugin(name = "LPM set dev launcher", parameterLabels = {}, returnLabels = {}, returnTypes = {},
            userAccessible = false)
    @Bootable
    public Object main(CommandLineArgumentList args) throws Exception {
        UIContext context = new UIContext();
        context.initialize();
        UITopiaController controller = new UITopiaController(context);
        context.setController(controller);
        context.setFrame(controller.getFrame());
        controller.getFrame().setVisible(true);
        controller.getMainView().showWorkspaceView();
        context.startup();

        UIPluginContext pluginContext = context.getMainPluginContext();
        List<String> files = args.isEmpty() ? DEFAULT_ARGS : args;
        List<File> lpmFiles = new ArrayList<>();
        XLog log = null;
        for (String arg : files) {
            String name = arg.toLowerCase();
            if (name.endsWith(".json") || name.endsWith(".zip")) {
                lpmFiles.add(new File(arg));
            } else {
                log = loadLog(new File(arg), pluginContext);
            }
        }

        LPMDiscoveryResult last = null;
        for (File file : lpmFiles) {
            last = loadLPMs(file, log, pluginContext);
        }
        if (last != null) {
            Resource resource = resource(last, context);
            SwingUtilities.invokeLater(() -> controller.getMainView().showViewsView(resource));
        }
        return null;
    }
}
