package io.quietstack.sb4.inventory;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.StringReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Streaming POM parser built on JDK StAX (no third-party dependencies) that keeps line numbers.
 * DTD processing and external entities are disabled so an untrusted POM cannot make the scanner fetch anything.
 * Only the elements the rules need are modelled: parent, packaging, properties, dependencies (project and
 * profile level, including dependencyManagement), build plugins with their flat configuration and modules.
 */
public final class PomParser {
    private PomParser() {
    }

    public static PomModel parse(String path, String xml) {
        try {
            XMLInputFactory factory = XMLInputFactory.newFactory();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
            factory.setProperty(XMLInputFactory.IS_COALESCING, Boolean.TRUE);
            XMLStreamReader reader = factory.createXMLStreamReader(new StringReader(xml));
            try {
                return new Session(path).run(reader);
            } finally {
                reader.close();
            }
        } catch (XMLStreamException e) {
            // A malformed POM still yields an empty model; other files are still scanned.
            return new PomModel(path, null, "jar", Map.of(), List.of(), List.of(), List.of());
        }
    }

    /** Single parsing session; one instance per POM, so mutable state is safe. */
    private static final class Session {
        private final String path;
        private final Deque<String> stack = new ArrayDeque<>();
        private final StringBuilder text = new StringBuilder();
        private final Map<String, String> properties = new LinkedHashMap<>();
        private final List<Dependency> dependencies = new ArrayList<>();
        private final List<BuildPlugin> plugins = new ArrayList<>();
        private final List<String> modules = new ArrayList<>();
        private String parentGroup = "";
        private String parentArtifact = "";
        private String parentVersion = "";
        private int parentLine = 0;
        private String packaging = "jar";
        private DependencyBuilder dependency;
        private PluginBuilder plugin;

        Session(String path) {
            this.path = path;
        }

        PomModel run(XMLStreamReader reader) throws XMLStreamException {
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    stack.push(reader.getLocalName());
                    onStart(reader.getLocation().getLineNumber());
                    text.setLength(0);
                } else if (event == XMLStreamConstants.CHARACTERS || event == XMLStreamConstants.CDATA) {
                    text.append(reader.getText());
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    onEnd(reader.getLocalName(), reader.getLocation().getLineNumber());
                    if (!stack.isEmpty()) {
                        stack.pop();
                    }
                    text.setLength(0);
                }
            }
            PomModel.ParentPom parent = parentArtifact.isEmpty()
                    ? null
                    : new PomModel.ParentPom(parentGroup, parentArtifact, parentVersion, parentLine);
            return new PomModel(path, parent, packaging, properties, dependencies, plugins, modules);
        }

        private String path() {
            StringBuilder sb = new StringBuilder();
            java.util.Iterator<String> descending = stack.descendingIterator();
            while (descending.hasNext()) {
                sb.append(descending.next()).append('/');
            }
            return sb.length() == 0 ? "" : sb.substring(0, sb.length() - 1);
        }

        private void onStart(int line) {
            String current = path();
            // 插件内部的 <plugin><dependencies><dependency> 属于插件自身依赖，不能当成项目依赖（否则 JDK-003/009/012 会误报）；
            // 通过路径包含 /plugins/plugin/ 识别 project/build 与 pluginManagement 下的插件依赖。
            if (current.endsWith("/dependencies/dependency") && !current.contains("/plugins/plugin/")) {
                dependency = new DependencyBuilder(line, current.contains("/profiles/profile/"));
            } else if (current.endsWith("/plugins/plugin")) {
                // pluginManagement 下的插件同样建模（managed=true），并标记来源以便回查被管理的版本
                plugin = new PluginBuilder(line, current.contains("/pluginManagement/"));
            } else if (current.equals("project/parent")) {
                parentLine = line;
            }
        }

        private void onEnd(String localName, int line) {
            String value = text.toString().trim();
            String current = path();
            if (current.equals("project/parent/groupId")) {
                parentGroup = value;
            } else if (current.equals("project/parent/artifactId")) {
                parentArtifact = value;
            } else if (current.equals("project/parent/version")) {
                parentVersion = value;
            } else if (current.equals("project/packaging")) {
                packaging = value.isEmpty() ? "jar" : value;
            } else if (current.startsWith("project/properties/") && current.indexOf('/', "project/properties/".length()) < 0) {
                properties.put(localName, value);
            } else if (current.equals("project/modules/module")) {
                modules.add(value);
            } else if (dependency != null && current.contains("/dependencies/dependency/")
                    && !current.contains("/exclusions/")) {
                dependency.field(localName, value);
            } else if (current.endsWith("/dependencies/dependency") && dependency != null) {
                dependencies.add(dependency.build());
                dependency = null;
            } else if (plugin != null) {
                // 以最后一个 /plugin/ 之后的路径判断 plugin 字段与平铺 configuration，兼容 profile 与 pluginManagement 前缀
                int marker = current.lastIndexOf("/plugin/");
                String suffix = marker >= 0 ? current.substring(marker + "/plugin/".length()) : "";
                if (current.endsWith("/plugin")) {
                    plugins.add(plugin.build());
                    plugin = null;
                } else if (suffix.equals("groupId") || suffix.equals("artifactId") || suffix.equals("version")) {
                    plugin.field(localName, value);
                } else if (suffix.startsWith("configuration/")
                        && suffix.indexOf('/', "configuration/".length()) < 0) {
                    plugin.configuration.put(suffix.substring("configuration/".length()), value);
                }
            }
        }
    }

    private static final class DependencyBuilder {
        private final int line;
        private final boolean inProfile;
        private String groupId = "";
        private String artifactId = "";
        private String version;
        private String scope;

        DependencyBuilder(int line, boolean inProfile) {
            this.line = line;
            this.inProfile = inProfile;
        }

        void field(String name, String value) {
            switch (name) {
                case "groupId" -> groupId = value;
                case "artifactId" -> artifactId = value;
                case "version" -> version = value.isEmpty() ? null : value;
                case "scope" -> scope = value.isEmpty() ? null : value;
                default -> {
                    // classifier, type, optional: not needed by rules
                }
            }
        }

        Dependency build() {
            return new Dependency(groupId, artifactId, version, scope, line, inProfile);
        }
    }

    private static final class PluginBuilder {
        private final int line;
        // true 表示该插件来自 <pluginManagement>：只管理版本、不直接执行，供 ToolchainRules 回查被管理版本
        private final boolean managed;
        private String groupId = "org.apache.maven.plugins";
        private String artifactId = "";
        private String version;
        private final Map<String, String> configuration = new HashMap<>();

        // managed 由 XML 路径是否含 /pluginManagement/ 决定；只有 pluginManagement 里的同名插件才会影响有效版本
        PluginBuilder(int line, boolean managed) {
            this.line = line;
            this.managed = managed;
        }

        void field(String name, String value) {
            switch (name) {
                case "groupId" -> groupId = value;
                case "artifactId" -> artifactId = value;
                case "version" -> version = value.isEmpty() ? null : value;
                default -> {
                    // extensions, executions: not needed by rules
                }
            }
        }

        BuildPlugin build() {
            return new BuildPlugin(groupId, artifactId, version, configuration, line, managed);
        }
    }
}
