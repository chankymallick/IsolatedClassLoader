package com.springdemo.isolatedclassloader;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@RestController
public class IsolatedController {

    @GetMapping("/isolated")
    public String isolated(@RequestParam(required = false, defaultValue = "D:\\TempJar") String jarPath,
                          @RequestParam(required = false, defaultValue = "org.apache.commons.lang3.StringUtils") String className) {
        try {
            Path path = Paths.get(jarPath);
            
            if (!path.toFile().exists()) {
                return "<pre>ERROR: Path not found at: " + path.toAbsolutePath() + "</pre>";
            }
            
            // Use IsolatedClassLoader for isolated loading
            // Each method call creates a NEW isolated environment
            
            String text = "hello world";
            String capitalized, reversed, upperCase, lowerCase;
            
            try (IsolatedClassLoader util1 = new IsolatedClassLoader(jarPath)) {
                capitalized = util1.invokeMethod(className, "capitalize", text);
            }
            
            try (IsolatedClassLoader util2 = new IsolatedClassLoader(jarPath)) {
                reversed = util2.invokeMethod(className, "reverse", text);
            }
            
            try (IsolatedClassLoader util3 = new IsolatedClassLoader(jarPath)) {
                upperCase = util3.invokeMethod(className, "upperCase", text);
            }
            
            try (IsolatedClassLoader util4 = new IsolatedClassLoader(jarPath)) {
                lowerCase = util4.invokeMethod(className, "lowerCase", "HELLO WORLD");
            }
            
            StringBuilder output = new StringBuilder();
            output.append("<pre>");
            output.append("ISOLATED CLASSLOADER ENDPOINT\n");
            output.append("(Using IsolatedClassLoader - pure reflection)\n");
            output.append("Each method call = NEW isolated environment\n");
            output.append("Jar Path: ").append(jarPath).append("\n");
            output.append("\n");
            output.append("Methods Called via Reflection:\n");
            output.append("Class: ").append(className).append("\n");
            output.append("capitalize('").append(text).append("') = ").append(capitalized).append(" [Isolated Env #1]\n");
            output.append("reverse('").append(text).append("') = ").append(reversed).append(" [Isolated Env #2]\n");
            output.append("upperCase('").append(text).append("') = ").append(upperCase).append(" [Isolated Env #3]\n");
            output.append("lowerCase('HELLO WORLD') = ").append(lowerCase).append(" [Isolated Env #4]\n");
            output.append("\n");
            output.append("✓ 4 separate isolated ClassLoaders created and destroyed\n");
            output.append("✓ Zero compile-time references to the library\n");
            output.append("✓ Complete isolation from application ClassLoader\n");
            output.append("</pre>");
            
            return output.toString();
            
        } catch (Exception e) {
            return "<pre>ERROR: " + e.getClass().getName() + ": " + e.getMessage() + "\n\n" +
                   "Stack Trace:\n" + getStackTrace(e) + "</pre>";
        }
    }
    
    private String getStackTrace(Exception e) {
        StringBuilder sb = new StringBuilder();
        for (StackTraceElement element : e.getStackTrace()) {
            sb.append(element.toString()).append("\n");
        }
        return sb.toString();
    }
}
