package com.springdemo.isolatedclassloader;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Isolated ClassLoader Utility
 * Loads jars from a folder in an isolated ClassLoader and invokes methods via reflection.
 * Can be copied to any Spring application for dynamic jar loading without compile-time dependencies.
 */
public class IsolatedClassLoader implements AutoCloseable {

    private final URLClassLoader isolatedClassLoader;
    
    public IsolatedClassLoader(String folderPath) throws Exception {
        this.isolatedClassLoader = createIsolatedClassLoader(folderPath);
    }

    public String invokeMethod(String fullClassName, String methodName, String methodParam) throws Exception {
        Class<?> targetClass = isolatedClassLoader.loadClass(fullClassName);
        Method method = targetClass.getMethod(methodName, String.class);
        Object result = method.invoke(null, methodParam);
        return result != null ? result.toString() : "null";
    }

    public String invokeMethod(String fullClassName, String constructorParam, String methodName, String methodParam) throws Exception {
        Class<?> targetClass = isolatedClassLoader.loadClass(fullClassName);
        
        // Create instance using constructor with string parameter
        Object instance = targetClass.getConstructor(String.class).newInstance(constructorParam);
        
        // Invoke method on the instance
        Method method = targetClass.getMethod(methodName, String.class);
        Object result = method.invoke(instance, methodParam);
        return result != null ? result.toString() : "null";
    }

    private static URLClassLoader createIsolatedClassLoader(String folderPath) throws Exception {
        Path folder = Paths.get(folderPath);
        File dir = folder.toFile();
        
        if (!dir.exists() || !dir.isDirectory()) {
            throw new IllegalArgumentException("Folder does not exist: " + folderPath);
        }
        
        File[] jarFiles = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".jar"));
        
        if (jarFiles == null || jarFiles.length == 0) {
            throw new IllegalArgumentException("No jar files found in folder: " + folderPath);
        }
        
        List<URL> urls = new ArrayList<>();
        for (File jarFile : jarFiles) {
            urls.add(jarFile.toURI().toURL());
        }
        
        return new ParentLastURLClassLoader(urls.toArray(new URL[0]), ClassLoader.getSystemClassLoader());
    }

    @Override
    public void close() throws Exception {
        if (isolatedClassLoader != null) {
            isolatedClassLoader.close();
        }
    }

    /**
     * Parent-last delegation for true isolation.
     * Loads classes from jars first before delegating to parent.
     */
    private static class ParentLastURLClassLoader extends URLClassLoader {
        
        public ParentLastURLClassLoader(URL[] urls, ClassLoader parent) {
            super(urls, parent);
        }

        @Override
        public Class<?> loadClass(String name) throws ClassNotFoundException {
            // Always delegate system classes to parent
            if (name.startsWith("java.") || name.startsWith("javax.") || 
                name.startsWith("sun.") || name.startsWith("jdk.")) {
                return super.loadClass(name);
            }

            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c == null) {
                    try {
                        c = findClass(name);
                    } catch (ClassNotFoundException e) {
                        c = super.loadClass(name);
                    }
                }
                return c;
            }
        }
    }

    public static void main(String[] args) {
        try (IsolatedClassLoader util = new IsolatedClassLoader("D:\\TempJar")) {
            String result1 = util.invokeMethod("org.apache.commons.lang3.StringUtils", "capitalize", "hello world");
            System.out.println("Result 1: " + result1);
            
            String result2 = util.invokeMethod("org.apache.commons.lang3.StringUtils", "reverse", "hello world");
            System.out.println("Result 2: " + result2);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
