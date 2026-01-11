# IsolatedClassLoader - Architecture Deep-Dive

## Table of Contents

1. [System Architecture](#system-architecture)
2. [ClassLoader Hierarchy](#classloader-hierarchy)
3. [Parent-Last Delegation Model](#parent-last-delegation-model)
4. [Memory Model](#memory-model)
5. [Thread Safety](#thread-safety)
6. [Resource Management](#resource-management)
7. [Design Decisions](#design-decisions)

## System Architecture

### Component Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                    Application Layer                         │
│  ┌──────────────┐         ┌─────────────────────────────┐  │
│  │ Your Code    │────────→│  IsolatedClassLoader API    │  │
│  └──────────────┘         └─────────────────────────────┘  │
└────────────────────────────────┬────────────────────────────┘
                                 │
┌────────────────────────────────▼────────────────────────────┐
│                 ClassLoader Layer                            │
│  ┌──────────────────────────────────────────────────────┐  │
│  │          ParentLastURLClassLoader                     │  │
│  │  • Parent-Last Delegation                             │  │
│  │  • System Class Bypass                                │  │
│  │  • Thread-Safe Class Loading                          │  │
│  └──────────────────────────────────────────────────────┘  │
└────────────────────────────────┬────────────────────────────┘
                                 │
┌────────────────────────────────▼────────────────────────────┐
│                    JAR Layer                                 │
│  ┌──────────┐  ┌──────────┐  ┌──────────┐  ┌──────────┐  │
│  │ JAR 1    │  │ JAR 2    │  │ JAR 3    │  │ JAR n    │  │
│  │ (URL 1)  │  │ (URL 2)  │  │ (URL 3)  │  │ (URL n)  │  │
│  └──────────┘  └──────────┘  └──────────┘  └──────────┘  │
└─────────────────────────────────────────────────────────────┘
```

### Data Flow

```
1. User Request
   ↓
2. IsolatedClassLoader.invokeMethod()
   ↓
3. ParentLastURLClassLoader.loadClass()
   ↓
4. Class Resolution (from JARs)
   ↓
5. Reflection API (Method.invoke())
   ↓
6. Return Result
```

## ClassLoader Hierarchy

### Standard Java ClassLoader Hierarchy

```
┌─────────────────────────────────────────┐
│   Bootstrap ClassLoader                  │
│   • Loads: java.*, javax.*               │
│   • Native code (C++)                    │
│   • JRE/lib/rt.jar                       │
└──────────────────┬──────────────────────┘
                   │ parent
┌──────────────────▼──────────────────────┐
│   Platform ClassLoader (Java 9+)        │
│   Extension ClassLoader (Java 8)        │
│   • Loads: java.sql.*, etc.             │
│   • Module path / ext dir                │
└──────────────────┬──────────────────────┘
                   │ parent
┌──────────────────▼──────────────────────┐
│   System/Application ClassLoader        │
│   • Loads: Application classes           │
│   • ClassPath (-cp flag)                 │
└──────────────────┬──────────────────────┘
                   │ parent
┌──────────────────▼──────────────────────┐
│   ParentLastURLClassLoader              │
│   • Loads: JAR files from folder        │
│   • **Parent-Last delegation**          │
│   • Isolated environment                 │
└─────────────────────────────────────────┘
```

### Our Implementation's Hierarchy

```java
ClassLoader.getSystemClassLoader()  // Parent
    ↓
ParentLastURLClassLoader(urls, systemClassLoader)
```

**Why SystemClassLoader as parent?**
- Access to all Java platform classes (`java.*`, `javax.*`, `java.sql.*`)
- Access to module path in Java 9+
- Compatibility across Java versions

**Alternative: null parent?**
- Only bootstrap ClassLoader available
- Missing: `java.sql.*`, `java.xml.*`, etc.
- Module system issues in Java 9+

## Parent-Last Delegation Model

### Standard (Parent-First) Model

```java
public Class<?> loadClass(String name) {
    // 1. Check if already loaded
    Class<?> c = findLoadedClass(name);
    if (c != null) return c;
    
    // 2. Ask parent FIRST (parent-first!)
    try {
        c = parent.loadClass(name);
        return c;
    } catch (ClassNotFoundException e) {
        // 3. Load from this ClassLoader LAST
        c = findClass(name);
        return c;
    }
}
```

**Result:** Parent's version always wins!

### Our Parent-Last Model

```java
public Class<?> loadClass(String name) {
    // 0. System classes ALWAYS go to parent
    if (isSystemClass(name)) {
        return super.loadClass(name);
    }
    
    // 1. Check if already loaded
    Class<?> c = findLoadedClass(name);
    if (c != null) return c;
    
    // 2. Try loading from JARs FIRST (parent-last!)
    try {
        c = findClass(name);
        return c;
    } catch (ClassNotFoundException e) {
        // 3. Ask parent LAST
        c = super.loadClass(name);
        return c;
    }
}
```

**Result:** Our JAR's version wins (unless it's a system class)!

### System Class Bypass Logic

```java
if (name.startsWith("java.") ||      // Core Java (java.lang, java.util)
    name.startsWith("javax.") ||     // Java extensions (javax.sql)
    name.startsWith("sun.") ||       // Internal sun classes
    name.startsWith("jdk.")) {       // JDK internal classes
    return super.loadClass(name);    // Always delegate to parent
}
```

**Why bypass system classes?**
- Security: Can't override core Java classes
- Stability: System classes must be consistent
- Compatibility: JVM expects specific implementations

### Class Loading Sequence Comparison

**Scenario:** Load `org.apache.commons.lang3.StringUtils`

**Parent-First:**
```
1. Check if loaded → No
2. Ask System ClassLoader
   → Found in application ClassPath (commons-lang3-3.12.0.jar)
   → Return version 3.12.0 ✅
3. Never checks isolated JARs ❌
```

**Parent-Last (Our Implementation):**
```
1. Check if loaded → No
2. Check isolated JARs
   → Found in isolated folder (commons-lang3-3.10.jar)
   → Return version 3.10 ✅
3. Would ask parent only if not found in JARs
```

## Memory Model

### Instance Structure

```
IsolatedClassLoader instance
├── isolatedClassLoader: URLClassLoader
│   ├── URL[] urls (JAR file URLs)
│   ├── Map<String, Class<?>> loadedClasses (cached)
│   └── Parent ClassLoader reference
└── Methods: invokeMethod(), close()
```

### Memory Allocation

```
Heap Memory
├── Application Classes (System ClassLoader)
│   ├── StringUtils (v3.12.0)  [100 KB]
│   └── ...
│
└── Isolated Classes (ParentLastURLClassLoader)
    ├── StringUtils (v3.10)    [95 KB]  ← Separate copy!
    └── ...
```

**Key Point:** Each ClassLoader has its own copy of classes.

### Class Identity

```java
// Application version
Class<?> appClass = Class.forName("org.apache.commons.lang3.StringUtils");

// Isolated version
Class<?> isolatedClass = isolatedClassLoader.loadClass(
    "org.apache.commons.lang3.StringUtils"
);

// These are DIFFERENT classes!
System.out.println(appClass == isolatedClass);  // false ❌

// instanceof fails across ClassLoaders
Object obj = isolatedClass.newInstance();
System.out.println(obj instanceof StringUtils);  // false ❌
```

**Reason:** Class identity = (Fully Qualified Name + ClassLoader)

### Garbage Collection

```
Reference Chain:
Application → IsolatedClassLoader → URLClassLoader → Loaded Classes

When to GC:
1. close() called → URLClassLoader closed → JARs released
2. IsolatedClassLoader reference = null
3. All objects of loaded classes = null
4. GC runs → All isolated classes unloaded
```

**Important:** ClassLoaders are GC roots. They won't be collected until:
- No references to the ClassLoader instance
- No references to any class loaded by it
- No instances of classes loaded by it

## Thread Safety

### Synchronized Class Loading

```java
synchronized (getClassLoadingLock(name)) {
    Class<?> c = findLoadedClass(name);
    if (c == null) {
        // Load class
    }
    return c;
}
```

**What it does:**
- Prevents concurrent loading of same class
- Uses class-name-specific lock (fine-grained locking)
- Thread-safe cache of loaded classes

### Concurrent Access Pattern

```java
// Thread 1
try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars")) {
    loader.invokeMethod("ClassA", "method", "param");
}

// Thread 2 (different instance)
try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars")) {
    loader.invokeMethod("ClassB", "method", "param");
}
```

**Safe:** Each thread has its own IsolatedClassLoader instance.

### Shared Instance (Requires External Synchronization)

```java
// Shared across threads
private static final IsolatedClassLoader SHARED_LOADER = 
    new IsolatedClassLoader("D:/jars");

// Thread 1
synchronized (SHARED_LOADER) {
    SHARED_LOADER.invokeMethod(...);
}

// Thread 2
synchronized (SHARED_LOADER) {
    SHARED_LOADER.invokeMethod(...);
}
```

**Note:** Class loading is thread-safe, but method invocation is not synchronized.

## Resource Management

### File Handle Lifecycle

```
1. Constructor
   ↓
   File[] jarFiles = dir.listFiles()
   ↓
   URLs created (file:///D:/jars/commons-lang3.jar)
   ↓
   URLClassLoader created
   ↓
   JARs opened (file handles acquired)

2. Usage
   ↓
   Classes loaded from JARs
   ↓
   JARs remain open

3. close()
   ↓
   urlClassLoader.close()
   ↓
   JAR file handles released
   ↓
   Files can be deleted/modified
```

### Windows vs Linux File Locking

**Windows:**
```
Open JAR → File LOCKED
close() → File UNLOCKED
Without close() → Cannot delete/modify JAR
```

**Linux/Mac:**
```
Open JAR → File can still be deleted
close() → Good practice, releases resources
```

### AutoCloseable Implementation

```java
@Override
public void close() throws Exception {
    if (isolatedClassLoader != null) {
        isolatedClassLoader.close();  // Closes all JAR connections
    }
}
```

**Try-with-resources pattern:**
```java
try (IsolatedClassLoader loader = new IsolatedClassLoader(...)) {
    // Use loader
} // Automatically calls close()
```

## Design Decisions

### Decision 1: Instance-Based vs Static

**Chosen: Instance-Based**

```java
// Instance-based (our choice)
try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars")) {
    loader.invokeMethod(...);
}
```

**Alternative: Static**
```java
// Static (rejected)
IsolatedClassLoader.invokeMethod("D:/jars", "ClassName", ...);
```

**Rationale:**
- ✅ Reusability: Create once, use multiple times
- ✅ Resource management: Control lifecycle with close()
- ✅ Caching: Loaded classes cached per instance
- ✅ Separation: Different instances = complete isolation

### Decision 2: Parent = SystemClassLoader vs null

**Chosen: SystemClassLoader**

```java
new ParentLastURLClassLoader(urls, ClassLoader.getSystemClassLoader());
```

**Alternative: null**
```java
new ParentLastURLClassLoader(urls, null);
```

**Rationale:**
- ✅ Java 9+ module compatibility
- ✅ Access to `java.sql.*`, `javax.*`
- ✅ Works consistently across Java versions
- ❌ Small risk of class leakage (mitigated by parent-last)

### Decision 3: Two invokeMethod() Overloads

**Chosen: Two Methods**

```java
// Static method
String invokeMethod(String className, String methodName, String param)

// Instance method
String invokeMethod(String className, String constructorParam, 
                   String methodName, String methodParam)
```

**Alternative: Single method with flags**
```java
String invokeMethod(String className, String methodName, String param, 
                   boolean isStatic, String constructorParam)
```

**Rationale:**
- ✅ Clear intent: Separate methods for separate use cases
- ✅ Type safety: Compile-time parameter checking
- ✅ Simpler API: No boolean flags
- ✅ Overloading: Natural Java pattern

### Decision 4: String Parameters Only

**Chosen: String parameters**

```java
public String invokeMethod(String className, String methodName, String param)
```

**Alternative: Object parameters**
```java
public Object invokeMethod(String className, String methodName, Object... params)
```

**Rationale:**
- ✅ Simplicity: Most common use case
- ✅ No type confusion: Single parameter type
- ❌ Limited flexibility: Only String parameters
- Future: Could add overload for Object[]

### Decision 5: Exception Handling Strategy

**Chosen: Propagate checked exceptions**

```java
public String invokeMethod(...) throws Exception {
    // Let exceptions bubble up
}
```

**Alternative: Catch and wrap**
```java
public String invokeMethod(...) {
    try {
        // ...
    } catch (Exception e) {
        throw new IsolatedClassLoaderException(e);
    }
}
```

**Rationale:**
- ✅ Flexibility: Caller decides how to handle
- ✅ Debugging: Full stack trace preserved
- ✅ Standard: Java reflection conventions
- ❌ Checked exceptions: Requires try-catch

## Performance Characteristics

### Time Complexity

| Operation | First Call | Subsequent Calls | Notes |
|-----------|-----------|------------------|-------|
| Constructor | O(n) | N/A | n = JAR files |
| loadClass() | O(m) | O(1) | m = JAR search, cached after |
| invokeMethod() | O(m + r) | O(r) | r = reflection overhead |
| close() | O(1) | N/A | Releases resources |

### Space Complexity

```
Memory Usage = Base + (Classes × Average Class Size) + JARs

Base: ~1 KB (ClassLoader object)
Classes: ~50-200 KB per class
JARs: Minimal (only URLs stored, not contents)

Example:
10 classes × 100 KB = 1 MB
+ 1 KB base
= ~1 MB per IsolatedClassLoader instance
```

### Benchmark Results (Typical)

```
Direct method call:        10 ns
Reflection (cached):       30 ns  (3x slower)
First class load:          1-5 ms
Subsequent class load:     <1 μs  (cached)
Constructor overhead:      100-500 μs
```

## Scalability Considerations

### Multiple Instances

```
Scenario: 100 IsolatedClassLoader instances

Memory: 100 × 1 MB = 100 MB
GC pressure: High (more objects)
File handles: 100 × n JARs

Recommendation: Pool and reuse instances
```

### Concurrent Requests

```
Scenario: 1000 requests/second

Option 1: Instance per request
  Memory: High churn, GC pressure
  Isolation: Perfect
  
Option 2: Shared pool (10 instances)
  Memory: Low, stable
  Isolation: Good (different instances)
  Throughput: Higher

Recommended: Pool with size = CPU cores × 2
```

## Next Steps

- **Code Explanation**: See [CODE_WALKTHROUGH.md](CODE_WALKTHROUGH.md)
- **Common Issues**: Check [TROUBLESHOOTING.md](TROUBLESHOOTING.md)
- **FAQs**: Visit [FAQ.md](FAQ.md)
