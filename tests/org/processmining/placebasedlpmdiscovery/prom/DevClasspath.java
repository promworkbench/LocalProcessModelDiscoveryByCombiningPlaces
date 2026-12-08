package org.processmining.placebasedlpmdiscovery.prom;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.*;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/**
 * Makes ProM find the plugins when the JVM was started with a shortened classpath.
 * <p>
 * ProM ({@code org.processmining.framework.boot.Boot}) registers plugins by scanning the URLs returned by
 * {@code ((URLClassLoader) ClassLoader.getSystemClassLoader()).getURLs()}. When IntelliJ shortens the command line
 * with a "JAR manifest" (needed on Windows once the classpath exceeds the command-line length limit), the JVM is
 * started with a single, empty jar whose manifest {@code Class-Path} lists the real classpath. Classes still load
 * through it, but {@code getURLs()} only returns that one jar, so ProM finds none of the plugins.
 * <p>
 * {@link #expandManifestClasspath()} adds the {@code Class-Path} entries of such manifest-only jars directly to the
 * system class loader (and to {@code java.class.path}), so that {@code getURLs()} returns them. Call it before
 * booting ProM. It only works on Java 8, where the system class loader is a {@link URLClassLoader}.
 */
public final class DevClasspath {

    private static boolean expanded;

    private DevClasspath() {
    }

    /**
     * Adds the {@code Class-Path} entries of every manifest-only jar on {@code java.class.path} to the system class
     * loader. Does nothing when there is no such jar, i.e. when the classpath was not shortened, and on any call
     * after the first: the added entries are not expanded in turn, as some library jars are manifest-only too and a
     * run with an unshortened classpath does not have their entries on the system class loader either.
     *
     * @return the URLs that were added
     */
    public static synchronized List<URL> expandManifestClasspath() throws IOException {
        if (expanded) {
            return new ArrayList<>();
        }
        expanded = true;
        ClassLoader systemClassLoader = ClassLoader.getSystemClassLoader();
        if (!(systemClassLoader instanceof URLClassLoader)) {
            throw new IllegalStateException("The system class loader is not a URLClassLoader (Java 9 or later?); "
                    + "ProM needs Java 8.");
        }
        URLClassLoader loader = (URLClassLoader) systemClassLoader;
        Set<URL> known = new LinkedHashSet<>(Arrays.asList(loader.getURLs()));

        List<URL> added = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            File file = new File(entry);
            if (!file.isFile() || !entry.toLowerCase().endsWith(".jar")) {
                continue;
            }
            for (URL url : manifestOnlyClassPath(file)) {
                if (known.add(url)) {
                    addUrl(loader, url);
                    added.add(url);
                }
            }
        }
        if (!added.isEmpty()) {
            appendToClassPathProperty(added);
            System.out.println("DevClasspath: added " + added.size() + " classpath entries from the manifest jar");
        }
        return added;
    }

    /**
     * The {@code Class-Path} entries of the jar if it is a shortened-classpath jar, else none: a library jar's own
     * {@code Class-Path} must not be expanded. A shortened-classpath jar holds nothing but its manifest and lists only
     * absolute {@code file:} URLs; some library jars (e.g. batik-rasterizer) also hold only a manifest, but list
     * relative names.
     */
    private static List<URL> manifestOnlyClassPath(File file) throws IOException {
        List<URL> urls = new ArrayList<>();
        try (JarFile jar = new JarFile(file)) {
            Manifest manifest = jar.getManifest();
            String classPath = manifest == null ? null :
                    manifest.getMainAttributes().getValue(Attributes.Name.CLASS_PATH);
            if (classPath == null || !onlyManifest(jar)) {
                return urls;
            }
            for (String spec : classPath.trim().split("\\s+")) {
                if (spec.isEmpty()) {
                    continue;
                }
                if (!spec.startsWith("file:")) {
                    return new ArrayList<>();
                }
                urls.add(new URL(spec));
            }
        } catch (MalformedURLException e) {
            throw new IOException("Invalid Class-Path entry in " + file, e);
        }
        return urls;
    }

    private static boolean onlyManifest(JarFile jar) {
        Enumeration<JarEntry> entries = jar.entries();
        while (entries.hasMoreElements()) {
            if (!entries.nextElement().getName().startsWith("META-INF/")) {
                return false;
            }
        }
        return true;
    }

    private static void addUrl(URLClassLoader loader, URL url) {
        try {
            Method addURL = URLClassLoader.class.getDeclaredMethod("addURL", URL.class);
            addURL.setAccessible(true);
            addURL.invoke(loader, url);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not add " + url + " to the system class loader", e);
        }
    }

    private static void appendToClassPathProperty(List<URL> urls) {
        StringBuilder classPath = new StringBuilder(System.getProperty("java.class.path"));
        for (URL url : urls) {
            try {
                classPath.append(File.pathSeparator).append(new File(url.toURI()).getPath());
            } catch (URISyntaxException | IllegalArgumentException e) {
                // not a local file: it is on the class loader, leave it out of the property
            }
        }
        System.setProperty("java.class.path", classPath.toString());
    }
}
