# IsolatedClassLoader - Complete Documentation

## Overview

**IsolatedClassLoader** is a utility class that enables dynamic loading and execution of JAR files in an isolated ClassLoader environment. It allows running multiple versions of the same library simultaneously without conflicts, making it ideal for plugin systems, multi-tenant applications, and dynamic code execution scenarios.

## Table of Contents

1. [Quick Start](#quick-start)
2. [Core Concepts](#core-concepts)
3. [Use Cases](#use-cases)
4. [Architecture Details](ARCHITECTURE.md)
5. [Code Walkthrough](CODE_WALKTHROUGH.md)
6. [Troubleshooting](TROUBLESHOOTING.md)
7. [FAQ](FAQ.md)

## Quick Start

### Basic Usage - Static Method Invocation

```java
try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/MyJars")) {
    String result = loader.invokeMethod(
        "org.apache.commons.lang3.StringUtils",  // Fully qualified class name
        "capitalize",                              // Static method name
        "hello world"                              // Method parameter
    );
    System.out.println(result); // Output: Hello World
} // Auto-closes and releases JAR file handles
```

### Advanced Usage - Instance Method Invocation

```java
try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/MyJars")) {
    String result = loader.invokeMethod(
        "com.example.MyClass",     // Fully qualified class name
        "constructor parameter",    // Constructor parameter (String)
        "processData",             // Instance method name
        "method parameter"         // Method parameter (String)
    );
    System.out.println(result);
}
```

## Core Concepts

### 1. ClassLoader Hierarchy

Java uses a hierarchical ClassLoader system:

```
Bootstrap ClassLoader (loads java.*, javax.*)
    ↓
System ClassLoader (loads application classes)
    ↓
IsolatedClassLoader (loads JAR files from folder)
```

### 2. Parent-First vs Parent-Last Delegation

**Standard (Parent-First) Delegation:**
1. Check if class already loaded
2. Ask parent ClassLoader
3. Load from current ClassLoader

**Parent-Last Delegation (Our Implementation):**
1. Check if class already loaded
2. **Try to load from JAR files first** ← Key difference!
3. If not found, ask parent ClassLoader

This enables true isolation by prioritizing classes from isolated JARs.

### 3. Why Isolation Matters

**Problem Without Isolation:**
```
Application ClassPath:
  ├── commons-lang3-3.12.0.jar
  └── MyApp.jar

Result: Can only use version 3.12.0
```

**Solution With IsolatedClassLoader:**
```
Application ClassPath:
  ├── commons-lang3-3.12.0.jar (used by app)
  
Isolated Directory:
  └── commons-lang3-3.10.jar (loaded in isolation)

Result: Both versions coexist! 🎉
```

### 4. Key Features

| Feature | Description | Benefit |
|---------|-------------|---------|
| **Parent-Last Delegation** | Loads from JARs first before parent | True isolation from application classes |
| **AutoCloseable** | Implements try-with-resources | Automatic cleanup of file handles |
| **Reflection API** | No compile-time dependencies | Load any class dynamically at runtime |
| **Cross-Platform** | Works on Windows/Linux/Mac | Write once, run anywhere |
| **Transitive Dependencies** | Loads all JARs in folder | Handles complex dependency trees |

## Use Cases

### 1. Multi-Version Support
Run different versions of the same library simultaneously:
```java
// Use App's version (3.12.0)
String result1 = StringUtils.capitalize("hello");

// Use isolated version (3.10.0)
try (IsolatedClassLoader loader = new IsolatedClassLoader("D:/OldVersion")) {
    String result2 = loader.invokeMethod(
        "org.apache.commons.lang3.StringUtils",
        "capitalize",
        "hello"
    );
}
```

### 2. Plugin System
Load plugins dynamically without restart:
```java
// Load plugin from user-provided JAR
try (IsolatedClassLoader loader = new IsolatedClassLoader(pluginDirectory)) {
    String result = loader.invokeMethod(
        "com.plugin.MetadataScanner",
        "connectionString",      // Constructor param
        "scanDatabase",          // Method to invoke
        "schemaName"             // Method param
    );
}
```

### 3. Multi-Tenant Applications
Each tenant gets isolated libraries:
```java
Map<String, String> tenantJarFolders = getTenantFolders();

for (String tenantId : tenantJarFolders.keySet()) {
    try (IsolatedClassLoader loader = new IsolatedClassLoader(
        tenantJarFolders.get(tenantId)
    )) {
        // Execute tenant-specific code in isolation
        String result = loader.invokeMethod(...);
    }
}
```

### 4. Testing Different Versions
Test your code against multiple library versions:
```java
String[] versions = {"v1.0", "v2.0", "v3.0"};

for (String version : versions) {
    try (IsolatedClassLoader loader = new IsolatedClassLoader(
        "D:/TestVersions/" + version
    )) {
        String result = loader.invokeMethod(...);
        System.out.println(version + ": " + result);
    }
}
```

## Project Structure

```
IsolatedClassLoader/
├── src/main/java/com/springdemo/isolatedclassloader/
│   ├── IsolatedClassLoader.java          # Main utility class
│   ├── IsolatedController.java           # Demo endpoint (isolated)
│   ├── HelloController.java              # Demo endpoint (application)
│   └── IsolatedClassLoaderApplication.java
├── docs/
│   ├── README.md                          # This file
│   ├── ARCHITECTURE.md                    # Architecture deep-dive
│   ├── CODE_WALKTHROUGH.md                # Line-by-line explanation
│   ├── TROUBLESHOOTING.md                 # Common issues & solutions
│   └── FAQ.md                             # Frequently asked questions
└── pom.xml
```

## Requirements

- **Java**: 8+ (tested on Java 17)
- **Build Tool**: Maven (optional, for building the project)
- **OS**: Windows, Linux, macOS

## Installation

### Option 1: Copy Single File
Simply copy [IsolatedClassLoader.java](../src/main/java/com/springdemo/isolatedclassloader/IsolatedClassLoader.java) to your project. No dependencies required!

### Option 2: Maven Dependency
(If you publish this as a library)
```xml
<dependency>
    <groupId>com.springdemo</groupId>
    <artifactId>IsolatedClassLoader</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

## Important Limitations

### 1. ⚠️ Version Conflicts Within Same ClassLoader
If two dependencies require incompatible versions of the same library, **only one ClassLoader instance cannot solve this**. You need separate IsolatedClassLoader instances.

### 2. ⚠️ Memory Overhead
Each IsolatedClassLoader instance loads classes into memory. Multiple instances = multiple copies of same classes.

### 3. ⚠️ Reflection Performance
Method invocation via reflection is slower than direct method calls (~2-3x overhead).

### 4. ⚠️ Security Concerns
Dynamic code execution poses security risks. See [TROUBLESHOOTING.md](TROUBLESHOOTING.md#security-considerations) for mitigation strategies.

### 5. ⚠️ Static State Isolation
Static fields in isolated classes are NOT shared with the same class in parent ClassLoader.

## Best Practices

### ✅ DO

1. **Use try-with-resources**
   ```java
   try (IsolatedClassLoader loader = new IsolatedClassLoader(...)) {
       // Your code
   } // Auto-closes
   ```

2. **Include ALL transitive dependencies**
   - If using Maven: Configure `maven-dependency-plugin` properly
   - Manual: Use `mvn dependency:copy-dependencies`

3. **Use forward slashes in paths**
   ```java
   new IsolatedClassLoader("C:/MyApp/libs") // Works everywhere
   ```

4. **Validate folder exists before creating loader**
   ```java
   File dir = new File(folderPath);
   if (!dir.exists()) {
       throw new IllegalArgumentException("Folder not found");
   }
   ```

5. **Handle exceptions properly**
   ```java
   try (IsolatedClassLoader loader = new IsolatedClassLoader(...)) {
       // ...
   } catch (ClassNotFoundException e) {
       // Missing class or JAR
   } catch (NoSuchMethodException e) {
       // Wrong method signature
   }
   ```

### ❌ DON'T

1. **Don't forget to close**
   ```java
   // BAD - file handles leak
   IsolatedClassLoader loader = new IsolatedClassLoader(...);
   loader.invokeMethod(...);
   // Forgot to close!
   ```

2. **Don't mix compile-time and runtime references**
   ```java
   // BAD - StringUtils is compile-time reference
   StringUtils.capitalize(...);
   
   // GOOD - Pure reflection
   loader.invokeMethod("org.apache.commons.lang3.StringUtils", ...);
   ```

3. **Don't assume classes are shared**
   ```java
   // Each ClassLoader has its own copy
   // instanceof checks may fail across ClassLoaders
   ```

4. **Don't use for security-critical isolation**
   - Java ClassLoaders are NOT security boundaries
   - Use containers (Docker) or separate processes

## Performance Characteristics

| Operation | Time Complexity | Notes |
|-----------|----------------|-------|
| Constructor | O(n) | n = number of JAR files |
| Class Loading | O(1) | Cached after first load |
| Method Invocation | O(1) | ~2-3x slower than direct call |
| close() | O(1) | Releases file handles |

## Next Steps

- **Understand Architecture**: Read [ARCHITECTURE.md](ARCHITECTURE.md)
- **Code Deep-Dive**: See [CODE_WALKTHROUGH.md](CODE_WALKTHROUGH.md)
- **Troubleshooting**: Check [TROUBLESHOOTING.md](TROUBLESHOOTING.md)
- **Common Questions**: Visit [FAQ.md](FAQ.md)

## License

This code is provided as-is for educational and commercial use.

## Support

For issues, questions, or contributions, please refer to the documentation files in the `docs/` directory.
