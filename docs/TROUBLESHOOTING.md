# IsolatedClassLoader - Troubleshooting Guide

## Table of Contents

1. [Common Errors](#common-errors)
2. [ClassLoader Issues](#classloader-issues)
3. [Reflection Problems](#reflection-problems)
4. [File System Issues](#file-system-issues)
5. [Performance Problems](#performance-problems)
6. [Security Considerations](#security-considerations)
7. [Debugging Techniques](#debugging-techniques)

---

## Common Errors

### Error 1: "Folder does not exist"

**Error Message:**
```
java.lang.IllegalArgumentException: Folder does not exist: D:/MyJars
```

**Cause:** Specified folder path doesn't exist or is not a directory.

**Solutions:**

1. **Check path exists:**
   ```java
   File dir = new File("D:/MyJars");
   System.out.println("Exists: " + dir.exists());
   System.out.println("Is directory: " + dir.isDirectory());
   ```

2. **Create directory if missing:**
   ```java
   File dir = new File("D:/MyJars");
   if (!dir.exists()) {
       dir.mkdirs();  // Create directory
   }
   ```

3. **Use absolute paths:**
   ```java
   // BAD (relative path - depends on working directory)
   new IsolatedClassLoader("jars")

   // GOOD (absolute path)
   new IsolatedClassLoader("D:/MyApp/jars")
   ```

4. **Use platform-independent paths:**
   ```java
   // Works on all platforms
   String jarPath = System.getProperty("user.home") + "/my-app/jars";
   new IsolatedClassLoader(jarPath);
   ```

---

### Error 2: "No jar files found in folder"

**Error Message:**
```
java.lang.IllegalArgumentException: No jar files found in folder: D:/MyJars
```

**Cause:** Folder exists but contains no `.jar` files.

**Solutions:**

1. **Verify JAR files exist:**
   ```powershell
   # Windows
   dir D:\MyJars\*.jar

   # Linux/Mac
   ls -l /path/to/jars/*.jar
   ```

2. **Check file extensions:**
   ```
   ✅ commons-lang3.jar
   ✅ guava.JAR (uppercase - works)
   ❌ library.zip (wrong extension)
   ❌ app.war (wrong extension)
   ```

3. **Copy JARs to folder:**
   ```java
   // Maven: Copy dependencies
   mvn dependency:copy-dependencies -DoutputDirectory=D:/MyJars
   ```

4. **List actual files in folder:**
   ```java
   File dir = new File("D:/MyJars");
   for (File file : dir.listFiles()) {
       System.out.println(file.getName());
   }
   ```

---

### Error 3: ClassNotFoundException

**Error Message:**
```
java.lang.ClassNotFoundException: org.apache.commons.lang3.StringUtils
```

**Cause:** Class not found in isolated JARs or parent ClassLoader.

**Solutions:**

1. **Verify JAR contains the class:**
   ```powershell
   # Windows
   jar tf commons-lang3.jar | findstr StringUtils

   # Linux/Mac
   jar tf commons-lang3.jar | grep StringUtils

   # Expected output:
   # org/apache/commons/lang3/StringUtils.class
   ```

2. **Check class name spelling:**
   ```java
   // Wrong:
   "org.apache.commons.lang3.StringUtil"  // Missing 's'

   // Correct:
   "org.apache.commons.lang3.StringUtils"
   ```

3. **Use fully qualified name:**
   ```java
   // Wrong:
   "StringUtils"  // Missing package

   // Correct:
   "org.apache.commons.lang3.StringUtils"
   ```

4. **Include all required JARs:**
   ```
   If class X depends on class Y:
   - Both X.jar and Y.jar must be in folder
   - Include ALL transitive dependencies
   ```

5. **Check for typos in package name:**
   ```java
   // Wrong:
   "org.apache.common.lang3.StringUtils"  // "common" not "commons"

   // Correct:
   "org.apache.commons.lang3.StringUtils"
   ```

---

### Error 4: NoSuchMethodException

**Error Message:**
```
java.lang.NoSuchMethodException: org.apache.commons.lang3.StringUtils.capitalize(java.lang.String)
```

**Cause:** Method doesn't exist, or signature doesn't match.

**Solutions:**

1. **Check method exists in documentation:**
   - Visit library's API documentation
   - Verify method name and parameters

2. **Verify parameter types match:**
   ```java
   // Our code expects:
   public static String capitalize(String str)

   // But library has:
   public static String capitalize(CharSequence cs)

   // Solution: Check actual signature
   ```

3. **List all methods in class:**
   ```java
   Class<?> clazz = loader.loadClass("org.apache.commons.lang3.StringUtils");
   for (Method method : clazz.getMethods()) {
       System.out.println(method.getName() + ": " + Arrays.toString(method.getParameterTypes()));
   }
   ```

4. **Check method is public:**
   ```java
   // Only public methods accessible via getMethod()
   // Private/protected methods throw NoSuchMethodException
   ```

5. **Verify method is static (for static invocation):**
   ```java
   Method method = clazz.getMethod("methodName", String.class);
   System.out.println("Is static: " + Modifier.isStatic(method.getModifiers()));
   ```

---

### Error 5: NoClassDefFoundError

**Error Message:**
```
java.lang.NoClassDefFoundError: com/fasterxml/jackson/core/Versioned
```

**Cause:** Missing transitive dependency.

**Explanation:**
```
You have:      jackson-databind.jar
Missing:       jackson-core.jar (dependency of jackson-databind)
```

**Solutions:**

1. **Include ALL transitive dependencies:**
   ```xml
   <!-- Maven: Include transitive dependencies -->
   <plugin>
       <groupId>org.apache.maven.plugins</groupId>
       <artifactId>maven-dependency-plugin</artifactId>
       <executions>
           <execution>
               <goals>
                   <goal>copy-dependencies</goal>
               </goals>
               <configuration>
                   <outputDirectory>${project.build.directory}/jars</outputDirectory>
                   <includeScope>runtime</includeScope>
                   <excludeTransitive>false</excludeTransitive>  ← Important!
               </configuration>
           </execution>
       </executions>
   </plugin>
   ```

2. **Check dependency tree:**
   ```bash
   mvn dependency:tree
   ```

3. **Download missing JAR:**
   ```
   Go to Maven Central: https://mvnrepository.com/
   Search for the missing class
   Download JAR and add to folder
   ```

4. **Common dependency groups:**
   ```
   Jackson: jackson-core + jackson-databind + jackson-annotations
   Log4j: log4j-api + log4j-core
   Hibernate: Multiple JARs required
   ```

---

## ClassLoader Issues

### Issue 1: Class Identity Mismatch

**Problem:**
```java
// Application ClassLoader
StringUtils appUtils = new StringUtils();

// Isolated ClassLoader
Class<?> isolatedClass = loader.loadClass("org.apache.commons.lang3.StringUtils");
Object isolatedUtils = isolatedClass.newInstance();

// This fails!
System.out.println(isolatedUtils instanceof StringUtils);  // false ❌
```

**Explanation:**
```
Class identity = Fully Qualified Name + ClassLoader

Application version:
  "org.apache.commons.lang3.StringUtils" + System ClassLoader

Isolated version:
  "org.apache.commons.lang3.StringUtils" + IsolatedClassLoader

These are DIFFERENT classes!
```

**Solution:**
```java
// Don't use instanceof across ClassLoaders
// Use reflection or string comparisons instead

// Check class name:
System.out.println(isolatedUtils.getClass().getName());

// Use reflection for operations:
Method method = isolatedUtils.getClass().getMethod("capitalize", String.class);
Object result = method.invoke(isolatedUtils, "hello");
```

---

### Issue 2: Static Field Isolation

**Problem:**
```java
public class Counter {
    private static int count = 0;
    public static void increment() { count++; }
    public static int getCount() { return count; }
}

// Application ClassLoader
Counter.increment();
System.out.println(Counter.getCount());  // 1

// Isolated ClassLoader
loader.invokeMethod("Counter", "increment", null);
String result = loader.invokeMethod("Counter", "getCount", null);
System.out.println(result);  // 0 ❌ Not 1!
```

**Explanation:**
```
Each ClassLoader has its own copy of static fields.
```

**Solution:**
```
If you need shared state:
1. Use database or file storage
2. Use messaging system
3. Pass state as parameters
4. Don't rely on static fields across ClassLoaders
```

---

### Issue 3: Parent ClassLoader Pollution

**Problem:**
```java
// Application has commons-lang3:3.12.0 in ClassPath
// Isolated folder has commons-lang3:3.10.jar

IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars");

// Sometimes loads 3.12.0 (from parent) instead of 3.10 ❌
```

**Cause:**
```
If parent-last delegation is not working correctly:
- System classes being loaded from parent
- Parent's version taking precedence
```

**Diagnostic:**
```java
Class<?> clazz = loader.loadClass("org.apache.commons.lang3.StringUtils");
System.out.println("ClassLoader: " + clazz.getClassLoader());

// Expected: ParentLastURLClassLoader
// If showing: AppClassLoader → Parent pollution!
```

**Solution:**
```java
// Ensure ParentLastURLClassLoader is used
// Check parent-last logic in loadClass() method

// Verify system class bypass:
if (name.startsWith("java.") || name.startsWith("javax.") ...) {
    return super.loadClass(name);  // Only for system classes
}

// For all other classes:
try {
    c = findClass(name);  // Try JARs FIRST
} catch (ClassNotFoundException e) {
    c = super.loadClass(name);  // Parent SECOND
}
```

---

## Reflection Problems

### Issue 1: InvocationTargetException

**Error Message:**
```
java.lang.reflect.InvocationTargetException
    at sun.reflect.NativeMethodAccessorImpl.invoke0(Native Method)
    ...
Caused by: java.lang.NullPointerException
    at MyClass.myMethod(MyClass.java:42)
```

**Cause:** Exception thrown by the invoked method itself.

**Explanation:**
```
method.invoke() wraps any exception in InvocationTargetException
```

**Solution:**
```java
try {
    Object result = method.invoke(instance, param);
} catch (InvocationTargetException e) {
    Throwable cause = e.getCause();  // Get the real exception
    System.err.println("Method threw: " + cause.getMessage());
    cause.printStackTrace();
}
```

---

### Issue 2: IllegalAccessException

**Error Message:**
```
java.lang.IllegalAccessException: class IsolatedClassLoader cannot access a member of class MyClass with modifiers "private"
```

**Cause:** Trying to access private method or field.

**Solutions:**

1. **Make method public:**
   ```java
   // In your class:
   public String myMethod(String param) { ... }  // public
   ```

2. **Use setAccessible (not recommended):**
   ```java
   Method method = clazz.getDeclaredMethod("privateMethod", String.class);
   method.setAccessible(true);  // Bypass access control
   Object result = method.invoke(instance, param);
   ```

3. **Use public API:**
   ```
   Design classes for reflection with public methods
   ```

---

## File System Issues

### Issue 1: JAR Files Locked on Windows

**Problem:**
```java
IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars");
loader.invokeMethod(...);

// Try to delete JAR:
Files.delete(Paths.get("D:/jars/library.jar"));  // IOException: File is locked ❌
```

**Cause:** Windows locks open files.

**Solution:**
```java
// Use try-with-resources:
try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars")) {
    loader.invokeMethod(...);
} // Automatically closes → releases locks

// Now can delete:
Files.delete(Paths.get("D:/jars/library.jar"));  // ✅
```

**Manual close:**
```java
IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars");
try {
    loader.invokeMethod(...);
} finally {
    loader.close();  // Important on Windows!
}
```

---

### Issue 2: Path Separators

**Problem:**
```java
// Windows:
new IsolatedClassLoader("D:\\MyApp\\jars")  // Works

// Linux:
new IsolatedClassLoader("D:\\MyApp\\jars")  // Doesn't work ❌
```

**Solution:**
```java
// Use forward slashes everywhere:
new IsolatedClassLoader("D:/MyApp/jars")  // Works on all platforms ✅

// Or use File.separator:
String path = "D:" + File.separator + "MyApp" + File.separator + "jars";

// Or use Paths (best):
Path jarPath = Paths.get("D:", "MyApp", "jars");
new IsolatedClassLoader(jarPath.toString());
```

---

### Issue 3: Permission Denied

**Error Message:**
```
java.io.IOException: Permission denied
```

**Cause:** No read permission on JAR files or directory.

**Solutions:**

**Linux/Mac:**
```bash
# Check permissions:
ls -l /path/to/jars

# Fix permissions:
chmod 755 /path/to/jars
chmod 644 /path/to/jars/*.jar
```

**Windows:**
```powershell
# Run as Administrator
# Or check folder properties → Security tab
```

---

## Performance Problems

### Issue 1: Slow First Load

**Problem:**
```
First method call: 5000 ms
Second method call: 10 ms
```

**Cause:** Class loading and JAR scanning is expensive.

**Solutions:**

1. **Reuse IsolatedClassLoader instances:**
   ```java
   // BAD (creates new ClassLoader every time):
   public String processData(String data) {
       try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars")) {
           return loader.invokeMethod(...);
       }
   }

   // GOOD (reuse ClassLoader):
   private static final IsolatedClassLoader SHARED_LOADER = 
       new IsolatedClassLoader("D:/jars");

   public String processData(String data) {
       return SHARED_LOADER.invokeMethod(...);
   }
   ```

2. **Use instance pool:**
   ```java
   private static final Queue<IsolatedClassLoader> LOADER_POOL = 
       new ConcurrentLinkedQueue<>();

   static {
       // Pre-create loaders
       for (int i = 0; i < 10; i++) {
           LOADER_POOL.add(new IsolatedClassLoader("D:/jars"));
       }
   }

   public String processData(String data) throws Exception {
       IsolatedClassLoader loader = LOADER_POOL.poll();
       try {
           return loader.invokeMethod(...);
       } finally {
           LOADER_POOL.offer(loader);  // Return to pool
       }
   }
   ```

3. **Warm up ClassLoader:**
   ```java
   IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars");
   
   // Pre-load commonly used classes:
   loader.invokeMethod("FrequentClass", "method", "dummy");
   
   // Now production calls are fast:
   loader.invokeMethod("FrequentClass", "method", "real data");
   ```

---

### Issue 2: Memory Leaks

**Problem:**
```
Application memory keeps growing
OutOfMemoryError after many IsolatedClassLoader creations
```

**Cause:** ClassLoaders not being garbage collected.

**Explanation:**
```
ClassLoader is GC root
If any reference to ClassLoader or its loaded classes exists:
  → ClassLoader cannot be GC'd
  → All loaded classes remain in memory
  → Memory leak
```

**Solutions:**

1. **Always close ClassLoaders:**
   ```java
   try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars")) {
       // Use loader
   } // Automatically closed
   ```

2. **Clear references:**
   ```java
   IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars");
   // ... use loader ...
   loader.close();
   loader = null;  // Clear reference
   ```

3. **Avoid storing loaded classes:**
   ```java
   // BAD (keeps reference to class):
   Class<?> loadedClass = loader.loadClass("MyClass");
   // Store loadedClass globally ❌

   // GOOD:
   // Use class immediately, don't store
   ```

4. **Monitor memory:**
   ```java
   // JVM args:
   -XX:+PrintGCDetails
   -XX:+HeapDumpOnOutOfMemoryError

   // VisualVM or JConsole to monitor ClassLoaders
   ```

---

### Issue 3: Too Many File Handles

**Error Message:**
```
java.io.IOException: Too many open files
```

**Cause:** Not closing ClassLoaders, file handles accumulate.

**Solution:**
```java
// Always use try-with-resources:
for (int i = 0; i < 1000; i++) {
    try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars")) {
        loader.invokeMethod(...);
    } // Closes and releases handles
}
```

**Check open file handles:**
```bash
# Linux:
lsof -p <pid> | grep jar

# Windows:
# Process Explorer → Process → Handles → Search for .jar
```

---

## Security Considerations

### Risk 1: Arbitrary Code Execution

**Threat:**
```
User uploads malicious JAR
→ IsolatedClassLoader loads it
→ Malicious code executes
```

**Mitigations:**

1. **Bytecode scanning:**
   ```java
   public boolean isJarSafe(File jarFile) throws Exception {
       JarFile jar = new JarFile(jarFile);
       Enumeration<JarEntry> entries = jar.entries();
       
       while (entries.hasMoreElements()) {
           JarEntry entry = entries.nextElement();
           if (entry.getName().endsWith(".class")) {
               byte[] classBytes = readClassBytes(jar, entry);
               
               // Check for dangerous patterns:
               if (containsPattern(classBytes, "Runtime.exec") ||
                   containsPattern(classBytes, "ProcessBuilder") ||
                   containsPattern(classBytes, "System.exit")) {
                   return false;  // Dangerous!
               }
           }
       }
       return true;
   }
   ```

2. **Whitelist approach:**
   ```java
   Set<String> ALLOWED_PACKAGES = Set.of(
       "org.apache.commons",
       "com.google.common",
       "com.fasterxml.jackson"
   );

   public boolean isClassAllowed(String className) {
       return ALLOWED_PACKAGES.stream()
           .anyMatch(className::startsWith);
   }
   ```

3. **Sandbox with Docker:**
   ```bash
   docker run --rm \
     --network=none \
     --read-only \
     --memory=512m \
     --cpus=0.5 \
     my-sandbox-image
   ```

4. **Separate process:**
   ```java
   ProcessBuilder pb = new ProcessBuilder(
       "java", "-jar", "sandbox.jar",
       "--jar-folder", jarFolder,
       "--class", className
   );
   Process process = pb.start();
   ```

---

### Risk 2: Path Traversal

**Threat:**
```java
// User input:
String jarFolder = "../../etc/passwd";

new IsolatedClassLoader(jarFolder);  // Accesses sensitive files ❌
```

**Mitigation:**
```java
public IsolatedClassLoader(String folderPath) throws Exception {
    // Canonicalize path:
    Path canonical = Paths.get(folderPath).toRealPath();
    
    // Check it's within allowed directory:
    Path allowedBase = Paths.get("/var/app/jars").toRealPath();
    if (!canonical.startsWith(allowedBase)) {
        throw new SecurityException("Path outside allowed directory");
    }
    
    this.isolatedClassLoader = createIsolatedClassLoader(canonical.toString());
}
```

---

## Debugging Techniques

### Technique 1: Enable ClassLoader Logging

```java
public class ParentLastURLClassLoader extends URLClassLoader {
    
    private static final boolean DEBUG = true;
    
    @Override
    public Class<?> loadClass(String name) throws ClassNotFoundException {
        if (DEBUG) {
            System.out.println("[DEBUG] Loading: " + name);
        }
        
        // System class check
        if (name.startsWith("java.")) {
            if (DEBUG) System.out.println("[DEBUG] → System class, delegate to parent");
            return super.loadClass(name);
        }
        
        // Check cache
        Class<?> c = findLoadedClass(name);
        if (c != null) {
            if (DEBUG) System.out.println("[DEBUG] → Found in cache");
            return c;
        }
        
        // Try JARs first
        try {
            c = findClass(name);
            if (DEBUG) System.out.println("[DEBUG] → Loaded from JAR");
            return c;
        } catch (ClassNotFoundException e) {
            if (DEBUG) System.out.println("[DEBUG] → Not in JARs, trying parent");
            return super.loadClass(name);
        }
    }
}
```

**Output:**
```
[DEBUG] Loading: org.apache.commons.lang3.StringUtils
[DEBUG] → Loaded from JAR
[DEBUG] Loading: java.lang.String
[DEBUG] → System class, delegate to parent
```

---

### Technique 2: Inspect Loaded Classes

```java
public void printLoadedClasses() {
    URLClassLoader ucl = (URLClassLoader) isolatedClassLoader;
    
    // Get URLs:
    URL[] urls = ucl.getURLs();
    System.out.println("JAR URLs:");
    for (URL url : urls) {
        System.out.println("  " + url);
    }
    
    // List classes (requires custom tracking):
    // See IsolatedJarClassLoader.getLoadedClasses() from project
}
```

---

### Technique 3: Verify Class Source

```java
public void verifyClassSource(String className) throws Exception {
    Class<?> clazz = isolatedClassLoader.loadClass(className);
    
    System.out.println("Class: " + clazz.getName());
    System.out.println("ClassLoader: " + clazz.getClassLoader());
    System.out.println("Package: " + clazz.getPackage());
    
    // Get source JAR:
    ProtectionDomain pd = clazz.getProtectionDomain();
    CodeSource cs = pd.getCodeSource();
    if (cs != null) {
        URL location = cs.getLocation();
        System.out.println("Loaded from: " + location);
    }
}
```

**Output:**
```
Class: org.apache.commons.lang3.StringUtils
ClassLoader: ParentLastURLClassLoader@abc123
Package: org.apache.commons.lang3
Loaded from: file:/D:/TempJar/commons-lang3-3.10.jar
```

---

### Technique 4: Compare Versions

```java
public void compareVersions() throws Exception {
    // Application version:
    String appVersion = StringUtils.class.getPackage().getImplementationVersion();
    System.out.println("Application version: " + appVersion);
    
    // Isolated version:
    Class<?> isolatedClass = loader.loadClass("org.apache.commons.lang3.StringUtils");
    String isolatedVersion = isolatedClass.getPackage().getImplementationVersion();
    System.out.println("Isolated version: " + isolatedVersion);
    
    // Compare:
    if (!appVersion.equals(isolatedVersion)) {
        System.out.println("✅ Isolation successful! Different versions.");
    } else {
        System.out.println("❌ Using same version - check parent-last logic.");
    }
}
```

---

## Quick Diagnostic Checklist

```
□ Folder exists and is accessible
□ Folder contains .jar files
□ All transitive dependencies included
□ Fully qualified class names used
□ Method signatures match exactly
□ IsolatedClassLoader closed after use (Windows)
□ Forward slashes used in paths
□ No compile-time references to isolated classes
□ Parent-last delegation working correctly
□ No memory leaks (ClassLoaders GC'd)
```

---

## Getting Help

**Steps to report an issue:**

1. **Gather information:**
   - Java version: `java -version`
   - OS: Windows/Linux/Mac
   - Error message and stack trace
   - JAR files in folder: `ls D:/jars`

2. **Minimal reproduction:**
   ```java
   public static void main(String[] args) throws Exception {
       try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars")) {
           String result = loader.invokeMethod(
               "com.example.MyClass",
               "myMethod",
               "parameter"
           );
           System.out.println(result);
       }
   }
   ```

3. **Check logs:**
   - Enable debug logging
   - Print ClassLoader hierarchy
   - Verify class sources

4. **Review documentation:**
   - [README.md](README.md)
   - [ARCHITECTURE.md](ARCHITECTURE.md)
   - [CODE_WALKTHROUGH.md](CODE_WALKTHROUGH.md)
   - [FAQ.md](FAQ.md)

---

## Next Steps

- **Architecture Details**: [ARCHITECTURE.md](ARCHITECTURE.md)
- **Code Explanation**: [CODE_WALKTHROUGH.md](CODE_WALKTHROUGH.md)
- **Common Questions**: [FAQ.md](FAQ.md)
