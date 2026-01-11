# IsolatedClassLoader - Frequently Asked Questions

## Table of Contents

1. [General Questions](#general-questions)
2. [Design Questions](#design-questions)
3. [Usage Questions](#usage-questions)
4. [Performance Questions](#performance-questions)
5. [Security Questions](#security-questions)
6. [Advanced Questions](#advanced-questions)

---

## General Questions

### Q1: What is IsolatedClassLoader?

**Answer:** A utility class that loads JAR files in an isolated ClassLoader environment, allowing you to run multiple versions of the same library simultaneously without conflicts.

**Key features:**
- Parent-last delegation (prioritizes isolated JARs)
- AutoCloseable (automatic resource cleanup)
- Reflection-based invocation (no compile-time dependencies)
- Cross-platform (Windows, Linux, Mac)

---

### Q2: When should I use IsolatedClassLoader?

**Use cases:**

✅ **Should use:**
- Running different versions of same library
- Plugin system with dynamic loading
- Multi-tenant applications (each tenant has different libraries)
- Testing code against multiple library versions
- Loading user-provided JARs at runtime

❌ **Should NOT use:**
- Simple single-version dependencies (use normal ClassPath)
- High-performance critical paths (reflection has overhead)
- Security-critical isolation (use containers instead)

---

### Q3: How does it differ from normal ClassLoader?

| Feature | Normal ClassLoader | IsolatedClassLoader |
|---------|-------------------|---------------------|
| **Delegation** | Parent-first | Parent-last |
| **Priority** | Application classes first | JAR files first |
| **Isolation** | Limited | True isolation |
| **Version conflicts** | First version wins | Can load multiple versions |
| **Use case** | Standard application | Dynamic loading |

**Example:**
```
Application has: commons-lang3:3.12.0
Isolated folder has: commons-lang3:3.10

Normal ClassLoader:
  → Always uses 3.12.0 (parent-first)

IsolatedClassLoader:
  → Uses 3.10 from JARs (parent-last)
  → Application still uses 3.12.0
  → Both coexist! ✅
```

---

### Q4: Does it work on all operating systems?

**Answer:** Yes! Tested on:
- ✅ Windows 10/11
- ✅ Linux (Ubuntu, RHEL, CentOS)
- ✅ macOS

**Platform considerations:**

**Windows:**
- JAR files are locked while open
- Must call `close()` to unlock files
- Use forward slashes in paths: `D:/jars`

**Linux/Mac:**
- No file locking (can delete open files)
- Case-sensitive file names
- `close()` still recommended

**All platforms:**
- Use forward slashes: `D:/jars` or `/home/user/jars`
- Avoid backslashes (except escaped: `D:\\jars`)

---

### Q5: What Java version is required?

**Minimum:** Java 8

**Recommended:** Java 17+

**Compatibility:**

| Java Version | Support | Notes |
|-------------|---------|-------|
| Java 8 | ✅ Yes | Fully supported |
| Java 11 | ✅ Yes | LTS, recommended |
| Java 17 | ✅ Yes | LTS, recommended |
| Java 21 | ✅ Yes | Latest LTS |

**Note:** Java 9+ module system is handled transparently by using SystemClassLoader as parent.

---

## Design Questions

### Q6: Why parent-last instead of parent-first?

**Parent-first (standard):**
```
loadClass("StringUtils")
  1. Check cache
  2. Ask parent → Found commons-lang3:3.12.0 ✅
  3. Return parent's version
  
Result: Always uses parent's version ❌
```

**Parent-last (our implementation):**
```
loadClass("StringUtils")
  1. Check cache
  2. Try JARs first → Found commons-lang3:3.10 ✅
  3. Return JAR's version
  
Result: Uses isolated version ✅
```

**Benefits:**
- True isolation
- Can override application dependencies
- Multiple versions coexist

---

### Q7: Why system classes bypass parent-last?

**System classes:** `java.*`, `javax.*`, `sun.*`, `jdk.*`

**Reasons:**

1. **Security:**
   ```java
   // Can't override core classes:
   java.lang.String
   java.lang.Object
   java.lang.ClassLoader
   ```

2. **JVM requirements:**
   ```java
   // JVM expects specific implementations:
   java.lang.Class
   java.lang.Thread
   ```

3. **Consistency:**
   ```java
   // instanceof checks require same class:
   obj instanceof String  // Must use same String class
   ```

4. **Performance:**
   ```java
   // Already loaded by bootstrap ClassLoader
   // No need to search JARs
   ```

---

### Q8: Why implement AutoCloseable?

**Benefits:**

1. **Automatic cleanup:**
   ```java
   try (IsolatedClassLoader loader = new IsolatedClassLoader(...)) {
       // Use loader
   } // Automatically calls close()
   ```

2. **Exception safety:**
   ```java
   try (IsolatedClassLoader loader = new IsolatedClassLoader(...)) {
       loader.invokeMethod(...);
       throw new RuntimeException();  // Exception thrown
   } // close() STILL called ✅
   ```

3. **Windows file locking:**
   ```java
   try (IsolatedClassLoader loader = new IsolatedClassLoader(...)) {
       // JARs locked
   } // JARs unlocked
   
   // Now can delete/modify JARs
   ```

4. **Memory management:**
   ```java
   // close() releases file handles
   // Makes ClassLoader eligible for GC
   ```

---

### Q9: Why two invokeMethod() overloads?

**Version 1: Static methods**
```java
String invokeMethod(String className, String methodName, String param)

// Usage:
loader.invokeMethod("StringUtils", "capitalize", "hello")

// Equivalent to:
StringUtils.capitalize("hello")
```

**Version 2: Instance methods**
```java
String invokeMethod(String className, String constructorParam, 
                   String methodName, String methodParam)

// Usage:
loader.invokeMethod("Processor", "config", "process", "data")

// Equivalent to:
Processor p = new Processor("config");
p.process("data");
```

**Why separate?**
- Clear intent
- Type safety
- Simpler API
- No boolean flags

---

### Q10: Why only String parameters?

**Current design:**
```java
public String invokeMethod(String className, String methodName, String param)
```

**Reasons:**

1. **Simplicity:**
   ```java
   // Simple API
   loader.invokeMethod("MyClass", "myMethod", "stringParam")
   ```

2. **Common use case:**
   ```java
   // Most reflection scenarios use String
   // Configuration, data processing, metadata
   ```

3. **Type safety:**
   ```java
   // No ambiguity
   // No class casting issues
   ```

4. **Extensibility:**
   ```java
   // Can add overloads later:
   // invokeMethod(String, Object[])
   // invokeMethod(String, Class<?>[], Object[])
   ```

**Workaround for other types:**
```java
// Pass JSON string:
String json = "{\"id\": 123, \"name\": \"test\"}";
loader.invokeMethod("Processor", "processJson", json);

// Or add overload yourself:
public Object invokeMethod(String className, String methodName, 
                          Class<?>[] paramTypes, Object[] params) {
    // ...
}
```

---

## Usage Questions

### Q11: Can I load classes from multiple folders?

**Current design:** Single folder only

**Workaround 1: Copy all JARs to one folder**
```bash
# Combine JARs:
cp /folder1/*.jar /combined/
cp /folder2/*.jar /combined/
IsolatedClassLoader loader = new IsolatedClassLoader("/combined");
```

**Workaround 2: Modify createIsolatedClassLoader()**
```java
public IsolatedClassLoader(String... folderPaths) throws Exception {
    List<URL> urls = new ArrayList<>();
    
    for (String folderPath : folderPaths) {
        Path folder = Paths.get(folderPath);
        File dir = folder.toFile();
        File[] jarFiles = dir.listFiles((d, name) -> name.endsWith(".jar"));
        
        for (File jarFile : jarFiles) {
            urls.add(jarFile.toURI().toURL());
        }
    }
    
    this.isolatedClassLoader = new ParentLastURLClassLoader(
        urls.toArray(new URL[0]),
        ClassLoader.getSystemClassLoader()
    );
}

// Usage:
loader = new IsolatedClassLoader("/folder1", "/folder2", "/folder3");
```

---

### Q12: How do I pass non-String parameters?

**Option 1: Add overload**
```java
public Object invokeMethod(String className, String methodName,
                          Class<?>[] paramTypes, Object[] params) throws Exception {
    Class<?> clazz = isolatedClassLoader.loadClass(className);
    Method method = clazz.getMethod(methodName, paramTypes);
    Object result = method.invoke(null, params);
    return result;
}

// Usage:
loader.invokeMethod(
    "Calculator",
    "add",
    new Class<?>[]{int.class, int.class},
    new Object[]{5, 3}
);
```

**Option 2: JSON serialization**
```java
// Pass data as JSON string:
String json = gson.toJson(myObject);
String resultJson = loader.invokeMethod("Processor", "process", json);
MyResult result = gson.fromJson(resultJson, MyResult.class);
```

---

### Q13: Can I access instance fields?

**No, not directly.** Use getter methods instead.

**Wrong approach:**
```java
// Can't access fields directly with current API ❌
Object fieldValue = loader.getField("MyClass", "myField");
```

**Correct approach:**
```java
// Define getter in your class:
public class MyClass {
    private String myField;
    
    public String getMyField() {  // Getter
        return myField;
    }
}

// Use getter:
String value = loader.invokeMethod("MyClass", "getMyField", null);
```

**Advanced: Access fields via reflection**
```java
public Object getFieldValue(String className, String fieldName) throws Exception {
    Class<?> clazz = isolatedClassLoader.loadClass(className);
    Field field = clazz.getDeclaredField(fieldName);
    field.setAccessible(true);  // Bypass private
    return field.get(null);  // For static fields
}
```

---

### Q14: How do I handle return types other than String?

**Current:** All results converted to String

**For primitive types:**
```java
// Method returns int:
public static int calculate(String input) { return 42; }

// Result:
String result = loader.invokeMethod("Calculator", "calculate", "input");
int number = Integer.parseInt(result);  // "42" → 42
```

**For objects:**
```java
// Method returns Object:
public static MyObject process(String input) { return new MyObject(); }

// Result:
String result = loader.invokeMethod("Processor", "process", "input");
// result is MyObject.toString()

// To get actual object (modify invokeMethod):
public Object invokeMethodObject(...) throws Exception {
    // ... load class and method ...
    Object result = method.invoke(null, param);
    return result;  // Return Object, not String
}
```

---

### Q15: Can I use this in Spring Boot?

**Yes!** It's framework-agnostic.

**Example:**
```java
@RestController
public class DynamicController {
    
    @GetMapping("/dynamic")
    public String executeDynamic(@RequestParam String jarFolder,
                                 @RequestParam String className,
                                 @RequestParam String method,
                                 @RequestParam String param) throws Exception {
        
        try (IsolatedClassLoader loader = new IsolatedClassLoader(jarFolder)) {
            return loader.invokeMethod(className, method, param);
        }
    }
}
```

**Production considerations:**
- Cache IsolatedClassLoader instances
- Validate inputs (security!)
- Handle exceptions gracefully
- Monitor performance

---

## Performance Questions

### Q16: What's the performance overhead?

**Benchmarks (typical):**

| Operation | Time | Comparison |
|-----------|------|------------|
| Direct method call | 10 ns | Baseline |
| Reflection (cached) | 30 ns | 3x slower |
| First class load | 1-5 ms | Initial overhead |
| Cached class load | <1 μs | Almost instant |
| Constructor | 100-500 μs | One-time cost |

**Conclusion:** 
- Initial load: Slow (ms)
- Subsequent calls: Fast (ns)
- Reflection overhead: ~3x slower than direct call

---

### Q17: How can I improve performance?

**1. Reuse IsolatedClassLoader instances:**
```java
// BAD (creates new ClassLoader each time):
public String process(String data) {
    try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars")) {
        return loader.invokeMethod(...);
    }
}

// GOOD (reuse):
private static final IsolatedClassLoader LOADER = 
    new IsolatedClassLoader("D:/jars");

public String process(String data) {
    return LOADER.invokeMethod(...);
}
```

**2. Use connection pooling:**
```java
private static final Queue<IsolatedClassLoader> pool = 
    new ConcurrentLinkedQueue<>();

static {
    for (int i = 0; i < 10; i++) {
        pool.add(new IsolatedClassLoader("D:/jars"));
    }
}
```

**3. Warm up classes:**
```java
// Pre-load frequently used classes:
loader.invokeMethod("CommonClass", "commonMethod", "dummy");
```

**4. Cache Method objects:**
```java
private Map<String, Method> methodCache = new ConcurrentHashMap<>();

public String invokeMethod(String className, String methodName, String param) {
    String key = className + "." + methodName;
    Method method = methodCache.computeIfAbsent(key, k -> {
        Class<?> clazz = isolatedClassLoader.loadClass(className);
        return clazz.getMethod(methodName, String.class);
    });
    
    Object result = method.invoke(null, param);
    return result.toString();
}
```

---

### Q18: How much memory does it use?

**Per IsolatedClassLoader instance:**
```
Base ClassLoader object:     ~1 KB
Loaded classes:              50-200 KB per class
JAR URLs:                    Minimal (just references)
Method cache:                ~100 bytes per method

Example:
10 classes × 100 KB = 1 MB
+ 1 KB overhead
≈ 1 MB per instance
```

**100 instances:** ~100 MB

**Memory leak risks:**
```java
// Leak: ClassLoader not closed
IsolatedClassLoader loader = new IsolatedClassLoader(...);
// ... use ...
// Forgot to close → Memory leak ❌

// Good:
try (IsolatedClassLoader loader = new IsolatedClassLoader(...)) {
    // ... use ...
} // Auto-closed ✅
```

---

## Security Questions

### Q19: Is it safe for dynamic code execution?

**Short answer:** No, not by itself.

**Risks:**

1. **Arbitrary code execution:**
   ```java
   // Malicious JAR:
   Runtime.getRuntime().exec("rm -rf /");
   ```

2. **Data exfiltration:**
   ```java
   // Read sensitive files:
   Files.readAllBytes("/etc/passwd");
   ```

3. **Resource exhaustion:**
   ```java
   // Infinite loop:
   while(true) { /* consume CPU */ }
   ```

**Mitigations:** See [TROUBLESHOOTING.md - Security](TROUBLESHOOTING.md#security-considerations)

---

### Q20: Can malicious code escape isolation?

**Yes, easily!**

**ClassLoader isolation ≠ Security boundary**

```java
// Malicious code CAN:
Runtime.getRuntime().exec("malicious command");  ✅ Works
System.exit(0);  ✅ Kills JVM
Files.delete("/important/file");  ✅ Deletes file

// ClassLoader isolation CANNOT prevent this!
```

**Real security requires:**
- Containers (Docker)
- Separate processes
- OS-level permissions
- Security Manager (deprecated in Java 17+)

---

### Q21: How do I sandbox user-provided JARs?

**Best practices:**

**1. Run in Docker container:**
```bash
docker run --rm \
  --network=none \
  --read-only \
  --memory=512m \
  --cpus=0.5 \
  --user=1000:1000 \
  my-sandbox-image
```

**2. Bytecode analysis:**
```java
// Scan for dangerous patterns before loading:
if (containsDangerousCode(jarFile)) {
    throw new SecurityException("Dangerous code detected");
}
```

**3. Separate process:**
```java
ProcessBuilder pb = new ProcessBuilder(
    "java", "-jar", "user-provided.jar"
);
Process process = pb.start();
```

**4. Resource limits:**
```bash
# JVM args:
java -Xmx512m -XX:MaxRAM=512m -jar app.jar
```

**5. Read-only filesystem:**
```bash
# Mount as read-only:
docker run -v /jars:/jars:ro ...
```

---

## Advanced Questions

### Q22: Can I chain multiple IsolatedClassLoaders?

**Yes!** Create ClassLoader hierarchy:

```java
// Parent IsolatedClassLoader:
IsolatedClassLoader parent = new IsolatedClassLoader("/common-jars");

// Child IsolatedClassLoader (uses parent):
public IsolatedClassLoader(String folderPath, ClassLoader parent) {
    this.isolatedClassLoader = new ParentLastURLClassLoader(
        loadJars(folderPath),
        parent.isolatedClassLoader  // Use parent as parent
    );
}

IsolatedClassLoader child = new IsolatedClassLoader("/specific-jars", parent);

// Class resolution:
child.loadClass("MyClass")
  → Try child's JARs first
  → Try parent's JARs second
  → Try system ClassLoader last
```

---

### Q23: How do I debug ClassLoader issues?

**Enable logging:**
```java
// Add to loadClass():
System.out.println("[DEBUG] Loading: " + name);
System.out.println("[DEBUG] From: " + 
    clazz.getProtectionDomain().getCodeSource().getLocation());
```

**Check class source:**
```java
Class<?> clazz = loader.loadClass("MyClass");
URL location = clazz.getProtectionDomain().getCodeSource().getLocation();
System.out.println("Loaded from: " + location);
```

**List loaded classes:**
```java
// Requires custom tracking in loadClass()
// See IsolatedJarClassLoader example from project
```

---

### Q24: Can I unload classes?

**Sort of.** Classes can't be unloaded individually, but ClassLoaders can be GC'd.

**How to "unload":**

1. **Close ClassLoader:**
   ```java
   loader.close();
   ```

2. **Clear all references:**
   ```java
   loader = null;
   clazz = null;
   instance = null;
   ```

3. **Trigger GC:**
   ```java
   System.gc();  // Suggest GC (not guaranteed)
   ```

4. **Wait for GC:**
   ```
   Eventually, JVM will:
   - Collect ClassLoader
   - Unload all its classes
   - Free memory
   ```

**Note:** GC timing is unpredictable!

---

### Q25: What are the limitations?

**Limitations:**

1. **Single String parameter only**
   - Can't pass complex objects directly
   - Workaround: Add overloads or use JSON

2. **Returns String only**
   - All results converted to String
   - Workaround: Modify invokeMethod return type

3. **Single folder for JARs**
   - Can't specify multiple folders
   - Workaround: Copy all JARs to one folder

4. **No field access**
   - Can only invoke methods
   - Workaround: Add getter methods

5. **Reflection overhead**
   - ~3x slower than direct calls
   - Workaround: Cache and reuse

6. **Not a security boundary**
   - Can't prevent malicious code
   - Workaround: Use containers or processes

7. **Memory overhead**
   - Each instance loads classes into memory
   - Workaround: Pool and reuse instances

8. **Static field isolation**
   - Each ClassLoader has own static fields
   - Cannot share state via static fields

---

## Next Steps

- **Overview**: [README.md](README.md)
- **Architecture**: [ARCHITECTURE.md](ARCHITECTURE.md)
- **Code Details**: [CODE_WALKTHROUGH.md](CODE_WALKTHROUGH.md)
- **Troubleshooting**: [TROUBLESHOOTING.md](TROUBLESHOOTING.md)
