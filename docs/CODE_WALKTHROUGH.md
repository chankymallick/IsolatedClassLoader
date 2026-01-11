# IsolatedClassLoader - Complete Code Walkthrough

## Table of Contents

1. [File Structure](#file-structure)
2. [Import Statements](#import-statements)
3. [Class Declaration](#class-declaration)
4. [Instance Variables](#instance-variables)
5. [Constructor](#constructor)
6. [Method: invokeMethod (Static)](#method-invokemethod-static)
7. [Method: invokeMethod (Instance)](#method-invokemethod-instance)
8. [Method: createIsolatedClassLoader](#method-createisolatedclassloader)
9. [Method: close](#method-close)
10. [Inner Class: ParentLastURLClassLoader](#inner-class-parentlasturlclassloader)
11. [Main Method (Demo)](#main-method-demo)

---

## File Structure

```java
package com.springdemo.isolatedclassloader;

// Imports (8 lines)

/**
 * Javadoc (3 lines)
 */
public class IsolatedClassLoader implements AutoCloseable {
    
    // Instance variable (1 line)
    
    // Constructor (3 lines)
    
    // invokeMethod - static version (5 lines)
    
    // invokeMethod - instance version (10 lines)
    
    // createIsolatedClassLoader (18 lines)
    
    // close (5 lines)
    
    // Inner class: ParentLastURLClassLoader (28 lines)
    
    // main method - demo (12 lines)
}
```

**Total Lines:** ~120 lines

---

## Import Statements

### Line 1-10: Package and Imports

```java
package com.springdemo.isolatedclassloader;
```
**Purpose:** Declares this class belongs to the `com.springdemo.isolatedclassloader` package.

---

```java
import java.io.File;
```
**Purpose:** `File` class for filesystem operations
- Used to check if folder exists
- Used to list JAR files in directory
- Platform-independent file handling

**Usage in code:**
```java
File dir = folder.toFile();
File[] jarFiles = dir.listFiles(...);
```

---

```java
import java.lang.reflect.Method;
```
**Purpose:** Reflection API for dynamic method invocation
- Load methods at runtime
- Invoke methods without compile-time binding
- Access method metadata

**Usage in code:**
```java
Method method = targetClass.getMethod(methodName, String.class);
Object result = method.invoke(null, methodParam);
```

---

```java
import java.net.URL;
```
**Purpose:** Uniform Resource Locator for JAR file references
- Convert file paths to URLs
- URLClassLoader requires URL format
- Platform-independent resource addressing

**Usage in code:**
```java
urls.add(jarFile.toURI().toURL());
```

---

```java
import java.net.URLClassLoader;
```
**Purpose:** Base class for our custom ClassLoader
- Loads classes from JAR files via URLs
- Built-in JAR handling
- Extends ClassLoader functionality

**Usage in code:**
```java
public class ParentLastURLClassLoader extends URLClassLoader { ... }
```

---

```java
import java.nio.file.Path;
```
**Purpose:** Modern file path representation (Java 7+)
- Better than `File` for path operations
- Immutable and thread-safe
- Works with `Paths.get()`

**Usage in code:**
```java
Path folder = Paths.get(folderPath);
```

---

```java
import java.nio.file.Paths;
```
**Purpose:** Factory methods for creating `Path` objects
- Parse string paths into `Path` objects
- Handles OS-specific separators automatically
- Validates path syntax

**Usage in code:**
```java
Path folder = Paths.get(folderPath);
```

**Why `Paths.get()` instead of `new File()`?**
- Automatically handles `/` and `\` separators
- Works on Windows, Linux, Mac without changes
- More modern API (Java 7+)

---

```java
import java.util.ArrayList;
```
**Purpose:** Dynamic array for collecting JAR URLs
- Resizable list
- Type-safe generic collection
- Converts to array for URLClassLoader

**Usage in code:**
```java
List<URL> urls = new ArrayList<>();
urls.add(...);
```

---

```java
import java.util.List;
```
**Purpose:** Interface for list collections
- Abstraction over ArrayList
- Allows easy switching to other List implementations
- Best practice for field/parameter types

**Usage in code:**
```java
List<URL> urls = new ArrayList<>();  // List interface, ArrayList implementation
```

---

## Class Declaration

### Line 12-16: Javadoc and Class Declaration

```java
/**
 * Isolated ClassLoader Utility
 * Loads jars from a folder in an isolated ClassLoader and invokes methods via reflection.
 * Can be copied to any Spring application for dynamic jar loading without compile-time dependencies.
 */
```
**Purpose:** Documentation
- Describes what the class does
- Use case: Dynamic JAR loading
- Portability: Can be copied to any project

---

```java
public class IsolatedClassLoader implements AutoCloseable {
```

**Breakdown:**
- `public`: Accessible from any package
- `class`: Type definition
- `IsolatedClassLoader`: Class name
- `implements AutoCloseable`: Contract for resource cleanup

**Why `AutoCloseable`?**
Enables try-with-resources pattern:
```java
try (IsolatedClassLoader loader = new IsolatedClassLoader(...)) {
    // Use loader
} // Automatically calls close()
```

**AutoCloseable contract:**
```java
public interface AutoCloseable {
    void close() throws Exception;
}
```

**Benefits:**
- ✅ Automatic resource cleanup
- ✅ Exception-safe closing
- ✅ No resource leaks
- ✅ Standard Java pattern

---

## Instance Variables

### Line 18: Instance Variable

```java
private final URLClassLoader isolatedClassLoader;
```

**Breakdown:**
- `private`: Only accessible within this class
- `final`: Cannot be reassigned after construction
- `URLClassLoader`: Type (can load from URLs/JARs)
- `isolatedClassLoader`: Variable name

**Why `final`?**
- Immutability: Once set in constructor, never changes
- Thread safety: No synchronization needed for reading
- Intent: This ClassLoader is tied to this instance's lifetime

**Type: `URLClassLoader`**
- Subclass of `ClassLoader`
- Can load classes from JAR files
- Accepts array of URLs (file:/// paths)

**Lifecycle:**
```
Constructor → Create URLClassLoader → Store in this field
                                          ↓
                                   Used for class loading
                                          ↓
close()     → Close URLClassLoader ← Still references it
```

---

## Constructor

### Line 20-22: Constructor

```java
public IsolatedClassLoader(String folderPath) throws Exception {
    this.isolatedClassLoader = createIsolatedClassLoader(folderPath);
}
```

**Line 20: Method signature**
```java
public IsolatedClassLoader(String folderPath) throws Exception
```

**Breakdown:**
- `public`: Can be instantiated from anywhere
- `IsolatedClassLoader`: Constructor name (same as class)
- `String folderPath`: Single parameter - path to JAR folder
- `throws Exception`: Can throw any exception (broad, but flexible)

**Why `throws Exception`?**
- Simplicity: Don't need custom exception types
- Flexibility: Caller handles exceptions their way
- Propagation: Doesn't hide underlying exceptions

**Typical exceptions:**
- `IllegalArgumentException`: Folder doesn't exist
- `MalformedURLException`: Invalid file path
- `IOException`: File system errors

---

**Line 21: Field initialization**
```java
this.isolatedClassLoader = createIsolatedClassLoader(folderPath);
```

**Breakdown:**
- `this.isolatedClassLoader`: Instance field
- `=`: Assignment
- `createIsolatedClassLoader(folderPath)`: Factory method call
- Result: URLClassLoader with all JARs loaded

**Execution flow:**
```
1. User calls: new IsolatedClassLoader("D:/jars")
2. Constructor invoked
3. createIsolatedClassLoader("D:/jars") called
   a. Lists JAR files
   b. Converts to URLs
   c. Creates ParentLastURLClassLoader
4. Result stored in this.isolatedClassLoader
5. Constructor returns new instance
```

**Why separate `createIsolatedClassLoader()` method?**
- Separation of concerns: Construction logic separate from initialization
- Testability: Factory method can be tested independently
- Reusability: Could be called from multiple constructors
- Readability: Complex logic not cluttering constructor

---

## Method: invokeMethod (Static)

### Line 24-28: Static Method Invocation

```java
public String invokeMethod(String fullClassName, String methodName, String methodParam) throws Exception {
    Class<?> targetClass = isolatedClassLoader.loadClass(fullClassName);
    Method method = targetClass.getMethod(methodName, String.class);
    Object result = method.invoke(null, methodParam);
    return result != null ? result.toString() : "null";
}
```

**Purpose:** Invoke a **static** method on a class loaded from isolated JARs.

---

**Line 24: Method signature**
```java
public String invokeMethod(String fullClassName, String methodName, String methodParam) throws Exception
```

**Parameters:**
1. `fullClassName`: e.g., `"org.apache.commons.lang3.StringUtils"`
   - Must be fully qualified (package + class name)
   - Used to load the class

2. `methodName`: e.g., `"capitalize"`
   - Name of the static method to invoke
   - Must exist in the target class

3. `methodParam`: e.g., `"hello world"`
   - The String parameter to pass to the method
   - Only supports single String parameter

**Return type: `String`**
- Method result converted to String
- Simplifies API (all results as String)
- null results return `"null"` string

**`throws Exception`:**
- `ClassNotFoundException`: Class not found in JARs
- `NoSuchMethodException`: Method doesn't exist or wrong signature
- `IllegalAccessException`: Method not accessible (private)
- `InvocationTargetException`: Exception thrown by invoked method

---

**Line 25: Load the class**
```java
Class<?> targetClass = isolatedClassLoader.loadClass(fullClassName);
```

**Breakdown:**
- `isolatedClassLoader`: Our custom ClassLoader instance
- `.loadClass(fullClassName)`: Loads class from isolated JARs
- `fullClassName`: e.g., `"org.apache.commons.lang3.StringUtils"`
- Returns: `Class<?>` object (wildcard generic)

**What happens internally:**
```
1. isolatedClassLoader.loadClass("org.apache.commons.lang3.StringUtils")
2. Checks if already loaded (cache)
3. If not loaded:
   a. Not a system class (doesn't start with java./javax.)
   b. Try findClass() - search JARs first (parent-last!)
   c. Find StringUtils.class in commons-lang3-3.10.jar
   d. Load bytecode into memory
   e. Cache the Class<?> object
4. Return Class<?> object
```

**`Class<?>` wildcard:**
- `?` means unknown type
- We don't know the specific class at compile time
- Works with any class loaded dynamically

**Example:**
```java
Class<?> clazz = loader.loadClass("org.apache.commons.lang3.StringUtils");
// clazz represents the StringUtils class from isolated JAR
```

---

**Line 26: Get the method**
```java
Method method = targetClass.getMethod(methodName, String.class);
```

**Breakdown:**
- `targetClass`: Class<?> object from previous line
- `.getMethod(...)`: Reflection API - gets public method
- `methodName`: e.g., `"capitalize"`
- `String.class`: Parameter type (method expects 1 String param)

**What `.getMethod()` does:**
```
1. Search for public method named "capitalize"
2. Method must accept exactly 1 parameter of type String
3. If found: Return Method object
4. If not found: Throw NoSuchMethodException
```

**Method signature matching:**
```java
// In StringUtils class:
public static String capitalize(String str) { ... }

// Our call:
getMethod("capitalize", String.class)

// Match: ✅ Name matches, parameter type matches
```

**What if method has different signature?**
```java
// Method in class:
public static String capitalize(String str, boolean force) { ... }

// Our call:
getMethod("capitalize", String.class)  // ❌ NoSuchMethodException
// Reason: Parameter count mismatch (1 vs 2)
```

**`String.class` vs `"String"`:**
- `String.class` is a Class<?> object representing String type
- Used by reflection to match parameter types
- Compile-time constant, no runtime lookup needed

---

**Line 27: Invoke the method**
```java
Object result = method.invoke(null, methodParam);
```

**Breakdown:**
- `method`: Method object from previous line
- `.invoke(...)`: Execute the method
- First parameter `null`: No instance (static method)
- Second parameter `methodParam`: Actual argument value

**Why `null` for first parameter?**
```java
// Static method signature:
public static String capitalize(String str) { ... }

// Invocation:
method.invoke(null, "hello")
                ↑
        No instance needed (it's static)
        
// Equivalent to:
StringUtils.capitalize("hello")
```

**For instance methods, you'd pass the instance:**
```java
Object instance = targetClass.newInstance();
method.invoke(instance, methodParam);
            ↑
    Instance required (non-static)
```

**What happens:**
```
1. method.invoke(null, "hello world")
2. JVM executes: StringUtils.capitalize("hello world")
3. Method runs and returns "Hello World"
4. Result stored in Object variable
```

**Return type: `Object`**
- Reflection doesn't know return type at compile time
- All return values boxed as Object
- null if method returns void

---

**Line 28: Convert result to String**
```java
return result != null ? result.toString() : "null";
```

**Breakdown:**
- Ternary operator: `condition ? trueValue : falseValue`
- `result != null`: Check if method returned something
- `result.toString()`: Convert Object to String
- `"null"`: Return string "null" if result is null

**Why not just `return (String) result`?**
```java
// Some methods return non-String:
Integer number = someMethod();  // Returns 42
return (String) number;  // ❌ ClassCastException

// Our approach:
return number.toString();  // ✅ Returns "42"
```

**Edge cases:**
```java
// Method returns null
return null != null ? ... : "null";  // Returns "null" ✅

// Method returns empty string
return "" != null ? "".toString() : "null";  // Returns "" ✅

// Method returns object
return obj != null ? obj.toString() : "null";  // Returns obj's string representation ✅
```

---

## Method: invokeMethod (Instance)

### Line 30-40: Instance Method Invocation

```java
public String invokeMethod(String fullClassName, String constructorParam, String methodName, String methodParam) throws Exception {
    Class<?> targetClass = isolatedClassLoader.loadClass(fullClassName);
    
    // Create instance using constructor with string parameter
    Object instance = targetClass.getConstructor(String.class).newInstance(constructorParam);
    
    // Invoke method on the instance
    Method method = targetClass.getMethod(methodName, String.class);
    Object result = method.invoke(instance, methodParam);
    return result != null ? result.toString() : "null";
}
```

**Purpose:** Invoke an **instance** method on an object created with a constructor.

---

**Line 30: Method signature**
```java
public String invokeMethod(String fullClassName, String constructorParam, String methodName, String methodParam) throws Exception
```

**This is an overloaded method:**
```java
// Version 1: Static method (3 parameters)
invokeMethod(className, methodName, param)

// Version 2: Instance method (4 parameters)
invokeMethod(className, constructorParam, methodName, methodParam)
```

**Parameters:**
1. `fullClassName`: Fully qualified class name
2. `constructorParam`: Parameter for the constructor
3. `methodName`: Method to invoke on the instance
4. `methodParam`: Parameter for the method

**Use case example:**
```java
// Class definition:
public class MyProcessor {
    private String config;
    
    public MyProcessor(String config) {  // Constructor
        this.config = config;
    }
    
    public String process(String data) {  // Instance method
        return config + ": " + data;
    }
}

// Usage:
loader.invokeMethod(
    "com.example.MyProcessor",   // className
    "CONFIG_VALUE",              // constructorParam
    "process",                   // methodName
    "input data"                 // methodParam
);
// Result: "CONFIG_VALUE: input data"
```

---

**Line 31: Load the class**
```java
Class<?> targetClass = isolatedClassLoader.loadClass(fullClassName);
```

Same as static version - loads the class from isolated JARs.

---

**Line 33-34: Create instance**
```java
// Create instance using constructor with string parameter
Object instance = targetClass.getConstructor(String.class).newInstance(constructorParam);
```

**Let's break this down step by step:**

**Step 1: Get the constructor**
```java
targetClass.getConstructor(String.class)
```
- Searches for a public constructor
- Constructor must accept exactly 1 String parameter
- Returns `Constructor<?>` object

**Step 2: Invoke constructor**
```java
.newInstance(constructorParam)
```
- Calls the constructor with `constructorParam` as argument
- Creates a new instance of the class
- Returns Object (the new instance)

**Complete chain:**
```java
targetClass.getConstructor(String.class)     // Get Constructor<?>
           .newInstance(constructorParam)     // Call it → creates instance
           
// Equivalent to:
new MyClass(constructorParam)
```

**Example:**
```java
// Class:
public class Greeter {
    private String greeting;
    public Greeter(String greeting) { this.greeting = greeting; }
    public String greet(String name) { return greeting + " " + name; }
}

// Reflection:
Class<?> clazz = loader.loadClass("Greeter");
Constructor<?> constructor = clazz.getConstructor(String.class);
Object instance = constructor.newInstance("Hello");

// Equivalent to:
Greeter instance = new Greeter("Hello");
```

**What if constructor doesn't exist?**
```java
// Class has no String constructor:
public class MyClass {
    public MyClass() { }  // No-arg constructor
}

// Our code:
targetClass.getConstructor(String.class)  // ❌ NoSuchMethodException
```

---

**Line 36-37: Get the method**
```java
// Invoke method on the instance
Method method = targetClass.getMethod(methodName, String.class);
```

Same as static version - gets the method by name and parameter type.

**Difference from static version:**
- This method is an **instance method** (not static)
- Requires an object to invoke on
- Can access instance fields

---

**Line 38: Invoke the method**
```java
Object result = method.invoke(instance, methodParam);
```

**Key difference from static version:**
```java
// Static version:
method.invoke(null, methodParam);
            ↑
         No instance

// Instance version:
method.invoke(instance, methodParam);
            ↑
     Instance required!
```

**What happens:**
```
1. method.invoke(instance, "input")
2. JVM executes: instance.methodName("input")
3. Method can access instance.config (instance fields)
4. Method returns result
5. Result stored in Object variable
```

**Example:**
```java
// Instance method in class:
public String greet(String name) {
    return this.greeting + " " + name;  // Uses instance field
}

// Reflection:
Object result = method.invoke(instance, "World");
// Equivalent to:
String result = instance.greet("World");
```

---

**Line 39: Return result**
```java
return result != null ? result.toString() : "null";
```

Same as static version - converts result to String.

---

## Method: createIsolatedClassLoader

### Line 42-64: Factory Method

```java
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
```

**Purpose:** Create a URLClassLoader with all JARs from a folder.

---

**Line 42: Method signature**
```java
private static URLClassLoader createIsolatedClassLoader(String folderPath) throws Exception
```

**Breakdown:**
- `private`: Only used within this class
- `static`: No instance needed (utility method)
- `URLClassLoader`: Returns our custom ClassLoader
- `String folderPath`: Path to folder containing JARs
- `throws Exception`: Can throw various exceptions

**Why `static`?**
- Called from constructor before instance fully initialized
- No instance state needed
- Pure function: input → output

---

**Line 43: Convert String to Path**
```java
Path folder = Paths.get(folderPath);
```

**What `Paths.get()` does:**
```java
// Input: String path
Paths.get("D:\\MyJars")        // Windows backslash
Paths.get("D:/MyJars")         // Windows forward slash (also works!)
Paths.get("/home/user/jars")   // Linux/Mac

// Output: Path object
// Automatically handles OS-specific separators
```

**Why not just use String?**
- Path is immutable and thread-safe
- Has useful methods: `.resolve()`, `.normalize()`, `.relativize()`
- Validates path syntax
- Better for modern Java code

---

**Line 44: Convert Path to File**
```java
File dir = folder.toFile();
```

**Why convert to File?**
- `File.listFiles()` method (no equivalent in Path API for filtering)
- Widely supported by older APIs
- Easier to check `exists()` and `isDirectory()`

**Path vs File:**
```
Path: Modern API (Java 7+)
  ↓ .toFile()
File: Legacy API (Java 1.0+)
  ↑ .toPath()
Path: Can convert back
```

---

**Line 46-48: Validation**
```java
if (!dir.exists() || !dir.isDirectory()) {
    throw new IllegalArgumentException("Folder does not exist: " + folderPath);
}
```

**Line 46: Condition check**
```java
!dir.exists() || !dir.isDirectory()
```

**Breakdown:**
- `!dir.exists()`: Folder doesn't exist at all
- `||`: Logical OR (either condition triggers error)
- `!dir.isDirectory()`: Path exists but it's a file, not a folder

**Truth table:**
| exists() | isDirectory() | !exists() || !isDir() | Result |
|----------|---------------|----------------------|---------|
| false    | false         | true \|\| true       | Throw ❌ |
| true     | false         | false \|\| true      | Throw ❌ |
| true     | true          | false \|\| false     | Continue ✅ |

**Why this order?**
```java
if (!dir.exists() || !dir.isDirectory())
//  ↑ Check first      ↑ Short-circuit: only checked if exists() is true
```

Short-circuit evaluation:
- If `!dir.exists()` is true, `!dir.isDirectory()` is NOT evaluated
- Efficient and safe (calling `isDirectory()` on non-existent file could throw)

---

**Line 47-48: Throw exception**
```java
throw new IllegalArgumentException("Folder does not exist: " + folderPath);
```

**Why `IllegalArgumentException`?**
- Standard Java exception for invalid method arguments
- Indicates caller error (wrong path provided)
- Unchecked exception (doesn't need to be declared)

**Error message format:**
```java
"Folder does not exist: " + folderPath

// Example:
"Folder does not exist: D:/NonExistent"
"Folder does not exist: /tmp/missing"
```

Includes the problematic path for easier debugging.

---

**Line 50: List JAR files**
```java
File[] jarFiles = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".jar"));
```

**Method: `listFiles(FilenameFilter)`**
- Lists files in directory
- Applies filter (lambda function)
- Returns `File[]` array (or null if directory is invalid)

**Lambda filter:**
```java
(d, name) -> name.toLowerCase().endsWith(".jar")
```

**Breakdown:**
- `(d, name)`: Parameters (directory, filename)
- `->`: Lambda operator
- `name.toLowerCase()`: Convert filename to lowercase
- `.endsWith(".jar")`: Check if ends with ".jar"

**Why `toLowerCase()`?**
```
Without toLowerCase():
  "commons-lang3.jar" ✅ matches
  "Commons-Lang3.JAR" ❌ doesn't match

With toLowerCase():
  "commons-lang3.jar" → "commons-lang3.jar" ✅ matches
  "Commons-Lang3.JAR" → "commons-lang3.jar" ✅ matches
```

**Example:**
```
Directory contents:
  commons-lang3.jar     ✅ Included
  Guava.JAR             ✅ Included (lowercase check)
  readme.txt            ❌ Excluded (not .jar)
  jackson-core.zip      ❌ Excluded (wrong extension)
```

**FilenameFilter interface:**
```java
@FunctionalInterface
public interface FilenameFilter {
    boolean accept(File dir, String name);
}

// Our lambda implements this interface:
(d, name) -> name.toLowerCase().endsWith(".jar")
```

---

**Line 52-54: Validate JAR files found**
```java
if (jarFiles == null || jarFiles.length == 0) {
    throw new IllegalArgumentException("No jar files found in folder: " + folderPath);
}
```

**Two conditions:**

**1. `jarFiles == null`**
- Happens if `listFiles()` fails
- Usually means permission denied or I/O error
- Rare in practice

**2. `jarFiles.length == 0`**
- Directory exists but contains no JAR files
- More common user error

**Why check both?**
```java
// Safe defensive programming:
if (jarFiles == null) {
    // Handle null case
} else if (jarFiles.length == 0) {
    // Handle empty case
}

// Simplified:
if (jarFiles == null || jarFiles.length == 0) {
    // Handle both cases together
}
```

---

**Line 56: Create URL list**
```java
List<URL> urls = new ArrayList<>();
```

**Purpose:** Collect URLs for all JAR files

**Why `List<URL>` not `URL[]`?**
- Don't know final size yet
- Dynamic resizing with ArrayList
- Convert to array later

**Generic type `<URL>`:**
- Type-safe collection
- Compile-time checking
- No casting needed when retrieving

---

**Line 57-59: Convert JARs to URLs**
```java
for (File jarFile : jarFiles) {
    urls.add(jarFile.toURI().toURL());
}
```

**Line 57: Enhanced for loop**
```java
for (File jarFile : jarFiles)
```
- Iterates over each File in jarFiles array
- `jarFile` is the loop variable (each JAR file)

**Line 58: Conversion chain**
```java
urls.add(jarFile.toURI().toURL());
```

**Step-by-step:**

**1. `jarFile` (File object)**
```
File: D:\TempJar\commons-lang3-3.10.jar
```

**2. `.toURI()` (Convert to URI)**
```
URI: file:///D:/TempJar/commons-lang3-3.10.jar
```

**3. `.toURL()` (Convert to URL)**
```
URL: file:///D:/TempJar/commons-lang3-3.10.jar
```

**4. `urls.add(...)` (Add to list)**
```
urls: [
  file:///D:/TempJar/commons-lang3-3.10.jar,
  file:///D:/TempJar/guava-33.0.0-jre.jar,
  ...
]
```

**Why File → URI → URL?**
```java
// File: OS-specific path
File: D:\TempJar\commons-lang3.jar

// URI: Standard format
URI: file:///D:/TempJar/commons-lang3.jar
//   ↑ Escapes special characters
//   ↑ Converts \ to /
//   ↑ Adds file:/// protocol

// URL: Network resource
URL: file:///D:/TempJar/commons-lang3.jar
//   ↑ URLClassLoader requires URL format
```

**Why not `new URL("file:///" + filePath)`?**
```java
// Manual (wrong):
new URL("file:///" + "D:\\Temp Jar\\file.jar")
// Result: file:///D:\Temp Jar\file.jar  ❌ Invalid (spaces and backslashes)

// Correct:
file.toURI().toURL()
// Result: file:///D:/Temp%20Jar/file.jar  ✅ Spaces escaped
```

---

**Line 61: Create ClassLoader**
```java
return new ParentLastURLClassLoader(urls.toArray(new URL[0]), ClassLoader.getSystemClassLoader());
```

**Breakdown:**

**1. `urls.toArray(new URL[0])`**

Converts List to array:
```java
List<URL> urls = [...];
URL[] urlArray = urls.toArray(new URL[0]);
```

**Why `new URL[0]` (empty array)?**
```java
// Idiomatic Java pattern:
urls.toArray(new URL[0])

// Alternative (older style):
urls.toArray(new URL[urls.size()])

// Modern preference: new URL[0]
// JVM optimizes internally (reuses or creates right-sized array)
```

**2. `ClassLoader.getSystemClassLoader()`**

Gets the system (application) ClassLoader:
```
Bootstrap ClassLoader
    ↓
System ClassLoader ← getSystemClassLoader() returns this
```

**Why system ClassLoader as parent?**
- Access to Java platform classes (`java.*`, `javax.*`)
- Access to module path in Java 9+
- Compatibility across Java versions

**Alternative: null parent?**
```java
new ParentLastURLClassLoader(urls, null)
```
- Only bootstrap ClassLoader available
- May cause `ClassNotFoundException` for `java.sql.*` etc.

**3. `new ParentLastURLClassLoader(...)`**

Creates our custom ClassLoader:
```java
new ParentLastURLClassLoader(
    urls.toArray(new URL[0]),          // JAR URLs
    ClassLoader.getSystemClassLoader()  // Parent ClassLoader
)
```

**Result:**
```
System ClassLoader (parent)
    ↓
ParentLastURLClassLoader
    ├── URL[0]: file:///D:/TempJar/commons-lang3.jar
    ├── URL[1]: file:///D:/TempJar/guava.jar
    └── URL[n]: ...
```

---

## Method: close

### Line 66-70: Resource Cleanup

```java
@Override
public void close() throws Exception {
    if (isolatedClassLoader != null) {
        isolatedClassLoader.close();
    }
}
```

**Purpose:** Release JAR file handles and clean up resources.

---

**Line 66: @Override annotation**
```java
@Override
```

**Purpose:**
- Indicates this method implements/overrides an interface or superclass method
- Compile-time check: Error if method doesn't actually override
- Documentation: Shows intent clearly

**Interface being implemented:**
```java
public interface AutoCloseable {
    void close() throws Exception;
}
```

---

**Line 67: Method signature**
```java
public void close() throws Exception
```

**Matches AutoCloseable contract:**
- Public visibility
- void return type (performs action, no result)
- throws Exception (allows any exception)

---

**Line 68-69: Null check and close**
```java
if (isolatedClassLoader != null) {
    isolatedClassLoader.close();
}
```

**Line 68: Null check**
```java
if (isolatedClassLoader != null)
```

**Why check for null?**
```java
// Scenario 1: Normal case
IsolatedClassLoader loader = new IsolatedClassLoader("D:/jars");
// isolatedClassLoader is set in constructor ✅

loader.close();  // Will close successfully

// Scenario 2: Constructor failed
try {
    IsolatedClassLoader loader = new IsolatedClassLoader("D:/nonexistent");
} catch (Exception e) {
    // Constructor threw exception
    // isolatedClassLoader might be null
}

// Scenario 3: Close called twice
loader.close();  // First call
loader.close();  // Second call - should be safe (idempotent)
```

**Best practice:**
- Always null-check before dereferencing
- Makes close() safe to call multiple times
- Prevents NullPointerException

---

**Line 69: Close the ClassLoader**
```java
isolatedClassLoader.close();
```

**What `URLClassLoader.close()` does:**
```java
public void close() throws IOException {
    // Close all JAR file connections
    // Release file handles
    // Allow files to be deleted/modified
}
```

**Before close():**
```
JVM
├── URLClassLoader
│   ├── JarFile("commons-lang3.jar") [OPEN] 🔓
│   ├── JarFile("guava.jar") [OPEN] 🔓
│   └── JarFile("gson.jar") [OPEN] 🔓

File System
├── commons-lang3.jar [LOCKED on Windows] 🔒
├── guava.jar [LOCKED on Windows] 🔒
└── gson.jar [LOCKED on Windows] 🔒
```

**After close():**
```
JVM
├── URLClassLoader
│   ├── JarFile("commons-lang3.jar") [CLOSED] ✅
│   ├── JarFile("guava.jar") [CLOSED] ✅
│   └── JarFile("gson.jar") [CLOSED] ✅

File System
├── commons-lang3.jar [UNLOCKED] 🔓
├── guava.jar [UNLOCKED] 🔓
└── gson.jar [UNLOCKED] 🔓
```

**OS differences:**

**Windows:**
- JARs are locked while open
- Cannot delete/modify locked files
- **Must call close()** to unlock

**Linux/Mac:**
- JARs not locked
- Can delete files even while open
- close() still good practice (releases resources)

---

**Complete close() flow:**
```
1. User calls: loader.close()
2. Check: isolatedClassLoader != null? ✅
3. Call: isolatedClassLoader.close()
4. URLClassLoader closes all JarFile connections
5. File handles released
6. Files unlocked (Windows)
7. Memory eligible for GC (if no other references)
```

---

## Inner Class: ParentLastURLClassLoader

### Line 72-98: Custom ClassLoader Implementation

```java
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
```

**Purpose:** Custom ClassLoader with parent-last delegation for true isolation.

---

**Line 72-75: Javadoc**
```java
/**
 * Parent-last delegation for true isolation.
 * Loads classes from jars first before delegating to parent.
 */
```

Explains the key difference from standard ClassLoaders.

---

**Line 76: Class declaration**
```java
private static class ParentLastURLClassLoader extends URLClassLoader {
```

**Breakdown:**
- `private`: Only accessible within IsolatedClassLoader class
- `static`: Not tied to IsolatedClassLoader instance
- `class ParentLastURLClassLoader`: Inner class name
- `extends URLClassLoader`: Inherits JAR loading capability

**Why `static` inner class?**
```java
// Static inner class (our choice):
private static class ParentLastURLClassLoader { ... }
// No reference to outer class
// Can be instantiated without outer class instance

// Non-static inner class (alternative):
private class ParentLastURLClassLoader { ... }
// Has implicit reference to outer class
// Requires outer class instance
// Unnecessary overhead here
```

**Why `private`?**
- Implementation detail
- External code doesn't need to know about this class
- Can be changed without breaking public API

**Why `extends URLClassLoader`?**
- URLClassLoader has built-in JAR loading
- Provides `findClass()` implementation
- Handles URL protocol (file://, http://, etc.)

---

**Line 78-80: Constructor**
```java
public ParentLastURLClassLoader(URL[] urls, ClassLoader parent) {
    super(urls, parent);
}
```

**Line 78: Constructor signature**
```java
public ParentLastURLClassLoader(URL[] urls, ClassLoader parent)
```

**Parameters:**
1. `URL[] urls`: Array of JAR file URLs
2. `ClassLoader parent`: Parent ClassLoader (delegation target)

---

**Line 79: Super constructor call**
```java
super(urls, parent);
```

**Calls URLClassLoader constructor:**
```java
public URLClassLoader(URL[] urls, ClassLoader parent) {
    this.urls = urls;
    this.parent = parent;
    // Initialize JAR file handlers
}
```

**Sets up:**
- URL array (JAR locations)
- Parent ClassLoader (for delegation)
- JAR file connection handlers

**Example:**
```java
URL[] urls = {
    new URL("file:///D:/jars/commons-lang3.jar"),
    new URL("file:///D:/jars/guava.jar")
};
ClassLoader parent = ClassLoader.getSystemClassLoader();

URLClassLoader loader = new URLClassLoader(urls, parent);
// Now loader can load classes from those JARs
```

---

**Line 82: Method override**
```java
@Override
public Class<?> loadClass(String name) throws ClassNotFoundException {
```

**Purpose:** Override default class loading behavior

**Default (parent-first) behavior:**
```java
// URLClassLoader's default loadClass():
public Class<?> loadClass(String name) {
    // 1. Check cache
    // 2. Ask parent first (parent-first!)
    // 3. Search this ClassLoader last
}
```

**Our override: Parent-last delegation**

---

**Line 83-87: System class bypass**
```java
// Always delegate system classes to parent
if (name.startsWith("java.") || name.startsWith("javax.") || 
    name.startsWith("sun.") || name.startsWith("jdk.")) {
    return super.loadClass(name);
}
```

**Line 84: Condition**
```java
if (name.startsWith("java.") || name.startsWith("javax.") || 
    name.startsWith("sun.") || name.startsWith("jdk."))
```

**Checks if class is a system class:**

| Prefix | Examples | Purpose |
|--------|----------|---------|
| `java.` | `java.lang.String`, `java.util.ArrayList` | Core Java classes |
| `javax.` | `javax.sql.DataSource`, `javax.net.ssl.SSLContext` | Java extensions |
| `sun.` | `sun.misc.Unsafe`, `sun.reflect.*` | Internal Sun/Oracle classes |
| `jdk.` | `jdk.internal.*`, `jdk.nashorn.*` | JDK internal classes |

**Why bypass system classes?**

**1. Security:**
```java
// Bad: Load java.lang.String from JAR
// Could override core behavior!
// JVM security prevents this, but better to not try
```

**2. Correctness:**
```java
// JVM expects specific implementations:
java.lang.Object, java.lang.Class, java.lang.ClassLoader

// Using different versions would break JVM
```

**3. Performance:**
```java
// System classes already loaded by bootstrap ClassLoader
// No need to search JARs
```

**4. Compatibility:**
```java
// instanceof checks expect consistent class identity:
Object obj = ...;
if (obj instanceof String) { ... }  // Expects java.lang.String from bootstrap
```

---

**Line 86: Delegate to parent**
```java
return super.loadClass(name);
```

**Calls URLClassLoader.loadClass():**
```java
public Class<?> loadClass(String name) {
    // Check if already loaded
    Class<?> c = findLoadedClass(name);
    if (c != null) return c;
    
    // Ask parent (delegates up hierarchy)
    return parent.loadClass(name);
}
```

**Delegation chain for system classes:**
```
ParentLastURLClassLoader
    ↓ super.loadClass("java.lang.String")
System ClassLoader
    ↓ parent.loadClass("java.lang.String")
Platform ClassLoader
    ↓ parent.loadClass("java.lang.String")
Bootstrap ClassLoader
    ↓ Loads from rt.jar (Java 8) or module (Java 9+)
Returns Class<?>
```

---

**Line 89: Synchronization**
```java
synchronized (getClassLoadingLock(name)) {
```

**Purpose:** Thread-safe class loading

**Why synchronization?**
```java
// Scenario: Two threads load same class simultaneously

Thread 1                          Thread 2
loadClass("MyClass")              loadClass("MyClass")
    ↓                                 ↓
Check cache (not found)           Check cache (not found)
    ↓                                 ↓
Start loading...                  Start loading...
    ↓                                 ↓
Define class                      Define class
    ↓                                 ↓
💥 LinkageError: Duplicate class definition
```

**With synchronization:**
```java
Thread 1                          Thread 2
synchronized (lock) {             synchronized (lock) {  ← Waits here
    Check cache                   
    Load class                    
    Define class                  
}                                     Check cache ← Finds it!
                                      Return cached ✅
                                  }
```

**`getClassLoadingLock(name)`:**
```java
// Returns a lock object specific to this class name
// Fine-grained locking (per class, not global)

synchronized (getClassLoadingLock("ClassA")) {
    // Thread 1 loading ClassA
}

synchronized (getClassLoadingLock("ClassB")) {
    // Thread 2 can load ClassB concurrently ✅
}
```

**Benefits:**
- Thread-safe class loading
- Fine-grained locks (high concurrency)
- Prevents LinkageError
- Standard ClassLoader practice

---

**Line 90: Check cache**
```java
Class<?> c = findLoadedClass(name);
```

**`findLoadedClass(name)`:**
- Internal ClassLoader method
- Checks if class already loaded by this ClassLoader
- Returns cached Class<?> or null

**Why check cache first?**
```java
// Avoid redundant loading:
loader.loadClass("MyClass");  // First call: Loads from JAR
loader.loadClass("MyClass");  // Second call: Returns cached ✅
                               // Without cache: Would load again ❌
```

**Cache structure (conceptual):**
```java
Map<String, Class<?>> classCache = {
    "org.apache.commons.lang3.StringUtils": Class<StringUtils>,
    "com.google.common.collect.ImmutableList": Class<ImmutableList>,
    ...
}
```

**Performance:**
```
First load:  1-5 ms (read JAR, parse bytecode, define class)
Cached load: <1 μs (HashMap lookup)
```

---

**Line 91-97: Load class (parent-last logic)**
```java
if (c == null) {
    try {
        c = findClass(name);
    } catch (ClassNotFoundException e) {
        c = super.loadClass(name);
    }
}
```

**Line 91: Not in cache**
```java
if (c == null) {
```
Class not previously loaded, need to load it now.

---

**Line 92-93: Try loading from JARs FIRST**
```java
try {
    c = findClass(name);
```

**`findClass(name)` (inherited from URLClassLoader):**
```java
protected Class<?> findClass(String name) {
    // 1. Convert class name to path
    //    "org.apache.commons.lang3.StringUtils"
    //    → "org/apache/commons/lang3/StringUtils.class"
    
    // 2. Search each JAR file
    for (URL url : urls) {
        // Open JAR
        JarFile jar = new JarFile(url);
        
        // Look for entry
        JarEntry entry = jar.getEntry("org/apache/commons/lang3/StringUtils.class");
        
        if (entry != null) {
            // 3. Read bytecode
            byte[] classBytes = readBytes(jar, entry);
            
            // 4. Define class (bytecode → Class<?>)
            return defineClass(name, classBytes, 0, classBytes.length);
        }
    }
    
    // Not found in any JAR
    throw new ClassNotFoundException(name);
}
```

**This is the KEY difference from parent-first:**
```
Parent-First:
1. Ask parent first
2. Search this ClassLoader

Parent-Last (Our implementation):
1. Search this ClassLoader FIRST ← Priority to our JARs!
2. Ask parent only if not found
```

---

**Line 94-95: Fallback to parent**
```java
} catch (ClassNotFoundException e) {
    c = super.loadClass(name);
}
```

**When does this happen?**
```java
// Class not in isolated JARs:
loadClass("com.mysql.cj.jdbc.Driver")

// Not found in isolated JARs:
findClass("com.mysql.cj.jdbc.Driver")  // throws ClassNotFoundException

// Fallback to parent:
super.loadClass("com.mysql.cj.jdbc.Driver")
// Searches system ClassPath
```

**Example scenario:**
```
Isolated JARs: commons-lang3.jar, guava.jar
Application CP: mysql-connector.jar

Load "StringUtils" → Found in commons-lang3.jar (isolated) ✅
Load "JdbcDriver" → Not in isolated JARs, found in application CP ✅
```

**Benefits:**
- ✅ Classes in isolated JARs take priority
- ✅ Can still access application classes if needed
- ✅ Best of both worlds

---

**Line 97: Return class**
```java
return c;
```

Returns the loaded Class<?> object (either from findClass or super.loadClass).

---

**Complete loadClass flow chart:**

```
loadClass("org.apache.commons.lang3.StringUtils")
    ↓
Is it a system class (java.*, javax.*, etc.)?
    ├─ Yes → super.loadClass() → Return ✅
    └─ No ↓
synchronized (getClassLoadingLock(name))
    ↓
Already loaded (cache)?
    ├─ Yes → Return cached Class<?> ✅
    └─ No ↓
Try findClass() (search JARs)
    ├─ Found → Return Class<?> ✅
    └─ Not found ↓
Try super.loadClass() (search parent)
    ├─ Found → Return Class<?> ✅
    └─ Not found → throw ClassNotFoundException ❌
```

---

## Main Method (Demo)

### Line 100-113: Demonstration Code

```java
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
```

**Purpose:** Demonstrate usage of IsolatedClassLoader

---

**Line 100: Main method signature**
```java
public static void main(String[] args) {
```

Standard Java application entry point.

---

**Line 101: Try-with-resources**
```java
try (IsolatedClassLoader util = new IsolatedClassLoader("D:\\TempJar")) {
```

**Breakdown:**
- `try (...)`: Try-with-resources statement
- `IsolatedClassLoader util = ...`: Create instance
- `"D:\\TempJar"`: Path to folder containing JARs
- Auto-closes when try block exits

**What happens:**
```
1. Create IsolatedClassLoader("D:\\TempJar")
2. Load all JARs from D:\TempJar
3. Execute try block
4. Automatically call util.close()
5. Release JAR file handles
```

**Windows path note:**
```java
"D:\\TempJar"  // Double backslash (escape sequence)
"D:/TempJar"   // Forward slash (also works on Windows!)
```

---

**Line 102-103: First method invocation**
```java
String result1 = util.invokeMethod("org.apache.commons.lang3.StringUtils", "capitalize", "hello world");
System.out.println("Result 1: " + result1);
```

**Invokes:**
```java
StringUtils.capitalize("hello world")
```

**From isolated JAR:**
```
D:\TempJar\commons-lang3-3.10.jar
```

**Expected output:**
```
Result 1: Hello World
```

**Flow:**
```
1. invokeMethod called
2. Load class "org.apache.commons.lang3.StringUtils"
   - Check cache: Not found
   - Try findClass(): Found in commons-lang3-3.10.jar ✅
   - Load and cache
3. Get method "capitalize" with parameter String.class
4. Invoke method with "hello world"
5. StringUtils.capitalize("hello world") executes
6. Returns "Hello World"
7. Convert to String (already String)
8. Print "Result 1: Hello World"
```

---

**Line 105-106: Second method invocation**
```java
String result2 = util.invokeMethod("org.apache.commons.lang3.StringUtils", "reverse", "hello world");
System.out.println("Result 2: " + result2);
```

**Invokes:**
```java
StringUtils.reverse("hello world")
```

**Expected output:**
```
Result 2: dlrow olleh
```

**Optimization: Class already loaded**
```
1. invokeMethod called
2. Load class "org.apache.commons.lang3.StringUtils"
   - Check cache: FOUND ✅ (from first call)
   - Return cached class (fast!)
3. Get method "reverse"
4. Invoke and return result
5. Print "Result 2: dlrow olleh"
```

---

**Line 108-110: Exception handling**
```java
} catch (Exception e) {
    e.printStackTrace();
}
```

**Catches any exception:**
- ClassNotFoundException
- NoSuchMethodException
- IOException (file system errors)
- IllegalArgumentException (folder doesn't exist)

**`e.printStackTrace()`:**
- Prints exception type, message, and stack trace
- Useful for debugging
- Shows exact line where error occurred

**Example output if JAR missing:**
```
java.lang.IllegalArgumentException: No jar files found in folder: D:\TempJar
    at IsolatedClassLoader.createIsolatedClassLoader(IsolatedClassLoader.java:52)
    at IsolatedClassLoader.<init>(IsolatedClassLoader.java:21)
    at IsolatedClassLoader.main(IsolatedClassLoader.java:101)
```

---

## Summary

### Key Concepts Covered

1. **Package and Imports** - Required Java classes for file I/O, reflection, and networking
2. **Class Declaration** - Public class implementing AutoCloseable for resource management
3. **Instance Variables** - URLClassLoader instance for loading classes from JARs
4. **Constructor** - Initializes ClassLoader with all JARs from specified folder
5. **invokeMethod (Static)** - Invokes static methods via reflection
6. **invokeMethod (Instance)** - Creates instance and invokes instance methods
7. **createIsolatedClassLoader** - Factory method to set up custom ClassLoader
8. **close** - Releases JAR file handles and cleans up resources
9. **ParentLastURLClassLoader** - Custom ClassLoader with parent-last delegation
10. **main** - Demonstration of usage

### Critical Design Patterns

| Pattern | Implementation | Benefit |
|---------|---------------|---------|
| **Factory Method** | createIsolatedClassLoader() | Separates construction logic |
| **Try-with-resources** | implements AutoCloseable | Automatic cleanup |
| **Strategy Pattern** | Parent-last delegation | Isolation behavior |
| **Template Method** | Override loadClass() | Customize class loading |
| **Cache Pattern** | findLoadedClass() | Performance optimization |

### Line Count Breakdown

| Section | Lines | Percentage |
|---------|-------|------------|
| Imports | 10 | 8% |
| Class docs & declaration | 4 | 3% |
| Instance variable | 1 | 1% |
| Constructor | 3 | 2% |
| invokeMethod (static) | 5 | 4% |
| invokeMethod (instance) | 10 | 8% |
| createIsolatedClassLoader | 22 | 18% |
| close | 5 | 4% |
| ParentLastURLClassLoader | 28 | 24% |
| main (demo) | 14 | 12% |
| **Total** | **~120** | **100%** |

---

## Next Steps

- **Architecture Understanding**: Read [ARCHITECTURE.md](ARCHITECTURE.md)
- **Troubleshooting Guide**: Check [TROUBLESHOOTING.md](TROUBLESHOOTING.md)
- **Common Questions**: Visit [FAQ.md](FAQ.md)
