package com.springdemo.isolatedclassloader;

import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public String hello() {
        String version = getCommonsLangVersion();
        String classLoaderName = StringUtils.class.getClassLoader().toString();
        
        // Use direct StringUtils methods - compile-time references
        String text = "hello world";
        String capitalized = StringUtils.capitalize(text);
        String reversed = StringUtils.reverse(text);
        String abbreviated = StringUtils.abbreviate("This is a very long text", 15);
        boolean isEmpty = StringUtils.isBlank("");
        
        StringBuilder output = new StringBuilder();
        output.append("<pre>");
        output.append("DEFAULT CLASSLOADER ENDPOINT\n");
        output.append("(Using direct method calls - compile-time references)\n");
        output.append("Version: ").append(version).append("\n");
        output.append("ClassLoader: ").append(classLoaderName).append("\n");
        output.append("\n");
        output.append("StringUtils Methods Demo:\n");
        output.append("capitalize('").append(text).append("') = ").append(capitalized).append("\n");
        output.append("reverse('").append(text).append("') = ").append(reversed).append("\n");
        output.append("abbreviate('This is a very long text', 15) = ").append(abbreviated).append("\n");
        output.append("isBlank('') = ").append(isEmpty).append("\n");
        output.append("</pre>");
        
        return output.toString();
    }

    private String getCommonsLangVersion() {
        Package pkg = StringUtils.class.getPackage();
        String version = pkg.getImplementationVersion();
        if (version == null) {
            version = "Unknown (loaded from: " + StringUtils.class.getProtectionDomain().getCodeSource().getLocation() + ")";
        }
        return version;
    }

}
