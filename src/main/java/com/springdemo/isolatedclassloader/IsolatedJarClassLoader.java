package com.springdemo.isolatedclassloader;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class IsolatedJarClassLoader extends URLClassLoader {

    private final List<String> loadedClasses = new CopyOnWriteArrayList<>();

    public IsolatedJarClassLoader(Path jarPath, ClassLoader parent) {
        super(new URL[]{toURL(jarPath)}, parent);
    }

    public IsolatedJarClassLoader(List<Path> jarPaths, ClassLoader parent) {
        super(toURLs(jarPaths), parent);
    }

    public static IsolatedJarClassLoader fromDirectory(Path directory, ClassLoader parent) {
        List<Path> jarPaths = new ArrayList<>();
        File dir = directory.toFile();
        if (dir.exists() && dir.isDirectory()) {
            File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".jar"));
            if (files != null) {
                for (File file : files) {
                    jarPaths.add(file.toPath());
                }
            }
        }
        return new IsolatedJarClassLoader(jarPaths, parent);
    }

    /**
     * Override to load classes from this ClassLoader first before delegating to parent.
     * This ensures isolation for the jar classes (parent-last delegation).
     * System classes (java.*, javax.*, etc.) are always loaded from parent.
     */
    @Override
    public Class<?> loadClass(String name) throws ClassNotFoundException {
        // Always delegate system classes to parent
        if (name.startsWith("java.") || name.startsWith("javax.") || 
            name.startsWith("sun.") || name.startsWith("jdk.")) {
            return super.loadClass(name);
        }

        synchronized (getClassLoadingLock(name)) {
            // Check if already loaded
            Class<?> c = findLoadedClass(name);
            if (c == null) {
                // Try to load from this ClassLoader's URLs first
                try {
                    c = findClass(name);
                    loadedClasses.add(name);
                } catch (ClassNotFoundException e) {
                    // If not found, delegate to parent
                    c = super.loadClass(name);
                }
            }
            return c;
        }
    }

    public List<String> getLoadedClasses() {
        return new ArrayList<>(loadedClasses);
    }

    private static URL toURL(Path path) {
        try {
            return path.toUri().toURL();
        } catch (Exception e) {
            throw new RuntimeException("Failed to convert path to URL: " + path, e);
        }
    }

    private static URL[] toURLs(List<Path> paths) {
        return paths.stream()
                .map(IsolatedJarClassLoader::toURL)
                .toArray(URL[]::new);
    }
}
