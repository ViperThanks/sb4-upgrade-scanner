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
        private final List<PomModel.Dependency> dependencies = new ArrayList<>();
        private final List<PomModel.Plugin> plugins = new ArrayList<>();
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
            if (current.endsWith("/dependencies/dependency")) {
                dependency = new DependencyBuilder(line, current.contains("/profiles/profile/"));
            } else if (current.endsWith("/build/plugins/plugin")) {
                plugin = new PluginBuilder(line);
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
            } else if (plugin != null && current.contains("/build/plugins/plugin/configuration/")) {
                String rest = current.substring(current.indexOf("/build/plugins/plugin/configuration/")
                        + "/build/plugins/plugin/configuration/".length());
                if (rest.indexOf('/') < 0) {
                    plugin.configuration.put(rest, value);
                }
            } else if (plugin != null && current.endsWith("/build/plugins/plugin/" + localName)
                    && (localName.equals("groupId") || localName.equals("artifactId") || localName.equals("version"))) {
                plugin.field(localName, value);
            } else if (current.endsWith("/build/plugins/plugin") && plugin != null) {
                plugins.add(plugin.build());
                plugin = null;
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

        PomModel.Dependency build() {
            return new PomModel.Dependency(groupId, artifactId, version, scope, line, inProfile);
        }
    }

    private static final class PluginBuilder {
        private final int line;
        private String groupId = "org.apache.maven.plugins";
        private String artifactId = "";
        private String version;
        private final Map<String, String> configuration = new HashMap<>();

        PluginBuilder(int line) {
            this.line = line;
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

        PomModel.Plugin build() {
            return new PomModel.Plugin(groupId, artifactId, version, configuration, line);
        }
    }
}
