package io.quietstack.sb4.source;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import io.quietstack.sb4.RepoRoot;
import io.quietstack.sb4.Scanner;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.ScanResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Adversarial inputs on the loader: Latin-1 / UTF-16 / BOM encodings, binaries with source-like names, empty
 * and malformed files, symbolic links, unreadable entries and CRLF line endings. None of them may abort a scan.
 */
@DisabledOnOs(OS.WINDOWS)
class ProjectLoaderEdgeCasesTest {

    @TempDir
    Path dir;

    static Path write(Path root, String relative, String text) throws IOException {
        return write(root, relative, text.getBytes(StandardCharsets.UTF_8));
    }

    static Path write(Path root, String relative, byte[] bytes) throws IOException {
        Path file = root.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.write(file, bytes);
        return file;
    }

    static Path write(Path root, String relative, String text, Charset charset) throws IOException {
        return write(root, relative, text.getBytes(charset));
    }

    static ScanResult scan(Path root) throws IOException {
        return new Scanner().scan(root, root.toString());
    }

    static List<String> keys(ScanResult result, String file) {
        List<String> keys = new ArrayList<>();
        for (Finding finding : result.findings()) {
            if (finding.file().equals(file)) {
                keys.add(finding.rule().id() + "@" + finding.line());
            }
        }
        return keys;
    }

    @Test
    void latin1PropertiesAndYamlAreDecodedLenientlyInsteadOfAborting() throws IOException {
        String properties = "# Caf\u00e9 setting kept in ISO-8859-1 since 2014\nspring.mvc.static-path-pattern=/static/**\n";
        write(dir, "src/main/resources/application.properties", properties, StandardCharsets.ISO_8859_1);
        write(dir, "src/main/resources/application.yml", "spring:\n  application:\n    name: caf\u00e9   # non-ASCII in Latin-1\n  mvc:\n    locale: de\n",
                StandardCharsets.ISO_8859_1);
        ScanResult result = scan(dir);
        assertEquals(List.of("SB4-027@2"), keys(result, "src/main/resources/application.properties"), "the ASCII key survives, only the comment is lossy");
        assertEquals(List.of("SB4-027@5"), keys(result, "src/main/resources/application.yml"));
        assertTrue(result.unreadable().isEmpty());
        SourceFile loaded = ProjectLoader.load(dir).byPath("src/main/resources/application.properties");
        assertNotNull(loaded);
        assertEquals("spring.mvc.static-path-pattern=/static/**", loaded.lines().get(1), "ASCII content is intact");
        assertEquals("# Caf\uFFFD setting kept in ISO-8859-1 since 2014", loaded.lines().get(0), "the Latin-1 byte becomes U+FFFD, the rest of the comment survives");
    }

    @Test
    void utf16FilesAreDecodedThroughTheirByteOrderMarkOrZeroPattern() throws IOException {
        String pom = "<project><dependencies><dependency><groupId>org.springframework.boot</groupId>"
                + "<artifactId>spring-boot-starter-undertow</artifactId></dependency></dependencies></project>\n";
        write(dir, "bom-be/pom.xml", "\uFEFF" + pom, StandardCharsets.UTF_16BE);            // BOM + big endian
        write(dir, "bom-le/src/main/resources/application.properties", "\uFEFFspring.mvc.locale=de\n", StandardCharsets.UTF_16LE); // BOM + little endian
        write(dir, "bomless-le/Dockerfile", "FROM openjdk:8-jre-alpine\n", StandardCharsets.UTF_16LE);       // no BOM: ASCII-heavy zero pattern
        write(dir, "bomless-be/pom.xml", pom, StandardCharsets.UTF_16BE);
        write(dir, "binary/Dockerfile", new byte[] {0x46, 0x00, 0x52, 0x00, 0x4f, 0x4d, 0x20, 0x00, 0x00, 0x01, 0x02, 0x03}); // zeros, but not a UTF-16 lane
        ScanResult result = scan(dir);
        assertEquals(List.of("SB4-003@1"), keys(result, "bom-be/pom.xml"));
        assertEquals(List.of("SB4-027@1"), keys(result, "bom-le/src/main/resources/application.properties"));
        assertEquals(List.of("JDK-019@1"), keys(result, "bomless-le/Dockerfile"));
        assertEquals(List.of("SB4-003@1"), keys(result, "bomless-be/pom.xml"));
        assertTrue(keys(result, "binary/Dockerfile").isEmpty());
        assertTrue(result.unreadable().isEmpty());
        assertEquals(StandardCharsets.UTF_16LE, TextFiles.utf16WithoutBom("FROM openjdk:8\n".getBytes(StandardCharsets.UTF_16LE)));
        assertEquals(StandardCharsets.UTF_16BE, TextFiles.utf16WithoutBom("<project/>\n".getBytes(StandardCharsets.UTF_16BE)));
        assertNull(TextFiles.utf16WithoutBom(new byte[] {0, 0, 0, 0, 0, 0, 0, 0}), "all-zero content is not text");
        assertNull(TextFiles.utf16WithoutBom("<project/>".getBytes(StandardCharsets.UTF_8)), "UTF-8 text has no zero lane");
        assertNull(TextFiles.utf16WithoutBom(new byte[] {0x46, 0x00}), "too short to tell");
        assertTrue(TextFiles.looksLikeText("FROM openjdk:8\n".getBytes(StandardCharsets.UTF_16LE)));
        assertFalse(TextFiles.looksLikeText(new byte[] {0x46, 0x00, 0x52, 0x00, 0x4f, 0x4d, 0x20, 0x00, 0x00, 0x01, 0x02, 0x03}));
    }

    @Test
    void utf8ByteOrderMarkIsStrippedFromEveryFileKind() throws IOException {
        String bom = "\uFEFF";
        write(dir, "pom.xml", bom + "<project><dependencies><dependency><groupId>org.springframework.boot</groupId>"
                + "<artifactId>spring-boot-starter-undertow</artifactId></dependency></dependencies></project>\n", StandardCharsets.UTF_8);
        write(dir, "src/main/resources/application.properties", bom + "spring.mvc.static-path-pattern=/static/**\n", StandardCharsets.UTF_8);
        write(dir, "src/main/java/demo/A.java", bom + "package demo;\nimport javax.annotation.PostConstruct;\nclass A {\n    @PostConstruct void init() {}\n}\n",
                StandardCharsets.UTF_8);
        write(dir, "build.gradle.kts", bom + "plugins { java }\ndependencies {\n    implementation(\"org.springframework.boot:spring-boot-starter-web\")\n}\n",
                StandardCharsets.UTF_8);
        write(dir, "src/main/resources/META-INF/spring.factories",
                bom + "org.springframework.boot.autoconfigure.EnableAutoConfiguration=demo.Config\n", StandardCharsets.UTF_8);
        write(dir, "double-bom/pom.xml", bom + bom + "<project><dependencies><dependency><groupId>org.springframework.boot</groupId>"
                + "<artifactId>spring-boot-starter-undertow</artifactId></dependency></dependencies></project>\n", StandardCharsets.UTF_8);
        ScanResult result = scan(dir);
        assertEquals(List.of("SB4-003@1"), keys(result, "pom.xml"), "a BOM before <?xml or <project> no longer blanks the POM model");
        assertEquals(List.of("SB4-027@1"), keys(result, "src/main/resources/application.properties"));
        assertEquals(List.of("JDK-012@2", "SB4-024@2"), keys(result, "src/main/java/demo/A.java"), "the import on line 2 is still recognised after a BOM");
        assertEquals(List.of("SB4-001@3"), keys(result, "build.gradle.kts"));
        assertEquals(List.of("JDK-001@1"), keys(result, "src/main/resources/META-INF/spring.factories"));
        assertEquals(List.of("SB4-003@1"), keys(result, "double-bom/pom.xml"), "stacked byte-order marks (utf-8-sig on an already marked file) are stripped too");
        SourceFile java = ProjectLoader.load(dir).byPath("src/main/java/demo/A.java");
        assertEquals("package demo;", java.lines().get(0));
    }

    @Test
    void binariesWithSourceLikeNamesAreSkippedNotScanned() throws IOException {
        byte[] binary = {'<', 'p', 'r', 'o', 'j', 'e', 'c', 't', '>', 0x00, 0x01, 0x02, (byte) 0xff, (byte) 0xfe, 0x00, '\n'};
        write(dir, "pom.xml", binary);
        write(dir, "src/main/java/demo/A.java", new byte[] {(byte) 0xca, (byte) 0xfe, (byte) 0xba, (byte) 0xbe, 0, 0, 0, 0});
        write(dir, "src/main/resources/application.yml", new byte[] {0x00, 0x00, 0x00});
        write(dir, "src/main/resources/application.properties", new byte[0]);
        write(dir, "pom2.xml", "text".getBytes(StandardCharsets.UTF_8));
        ProjectScan project = ProjectLoader.load(dir);
        assertEquals(List.of("src/main/resources/application.properties"), project.files().stream().map(SourceFile::relativePath).sorted().toList(),
                "NUL bytes mark a file as binary; empty and text files load; pom2.xml is not a POM by name");
        ScanResult result = scan(dir);
        assertTrue(result.findings().isEmpty());
        assertTrue(result.unreadable().isEmpty(), "binary is a skip, not an error");
    }

    @Test
    void emptyAndWhitespaceOnlyFilesOfEveryKindProduceNoFindings() throws IOException {
        for (String file : List.of("pom.xml", "src/main/java/demo/A.java", "src/main/resources/application.yml",
                "src/main/resources/application.properties", "src/main/resources/META-INF/spring.factories", "Dockerfile",
                "start.sh", "jvm.options", "Procfile", "build.gradle.kts", "build.gradle", "gradle/libs.versions.toml",
                "gradle/wrapper/gradle-wrapper.properties", "deploy/k8s/deployment.yaml")) {
            write(dir, file, "");
        }
        write(dir, "src/main/java/demo/B.java", "\n\r\n  \n\t\n");
        write(dir, "Dockerfile.jdk21", "\r\n");
        ScanResult result = scan(dir);
        assertTrue(result.findings().isEmpty());
        ProjectScan project = ProjectLoader.load(dir);
        assertEquals(16, project.files().size());
        assertEquals(1, project.byPath("pom.xml").lines().size(), "an empty file is one empty line, never zero");
        assertEquals(List.of("", "", "  ", "\t"), project.byPath("src/main/java/demo/B.java").lines(), "4 lines: a trailing newline ends the last line, it does not open a new one");
    }

    @Test
    void malformedXmlAndYamlDegradeToNoFindingsWithoutThrowing() throws IOException {
        write(dir, "pom.xml", "<project><dependencies><dependency><groupId>org.springframework.boot</groupId>"
                + "<artifactId>spring-boot-starter-undertow</artifactId></dependency>"); // truncated: no closing tags
        write(dir, "module/pom.xml", "<project><properties><java.version>1.8</java.version><java.version></properties></project>"); // mismatched tag
        write(dir, "src/main/resources/application.yml", "spring:\n  threads:\n    virtual:\n      enabled: [true\n  datasource:\n    hikari:\n      maximum-pool-size: \"4\n");
        write(dir, "src/main/resources/application.properties", "=\n:value\nkey\nspring.mvc.static-path-pattern: /static/**\n");
        write(dir, "build.gradle.kts", "dependencies {\n    implementation(\"unterminated\n");
        ScanResult result = scan(dir);
        assertTrue(keys(result, "pom.xml").isEmpty(), "a truncated POM yields an empty model, not an exception (no SB4-003 for its undertow starter)");
        assertEquals(List.of("JDK-019@1"), keys(result, "module/pom.xml"), "the raw-line pin pass still works on a POM whose model could not be parsed");
        assertEquals(List.of("SB4-027@4"), keys(result, "src/main/resources/application.properties"), "garbage lines are skipped, real keys still parse");
        assertTrue(keys(result, "src/main/resources/application.yml").isEmpty(), "the unclosed flow sequence never becomes a property");
        assertTrue(result.unreadable().isEmpty());
    }

    @Test
    void symbolicLinksAreNeverFollowedLoadedOrReported() throws IOException {
        write(dir, "real/pom.xml", "<project><dependencies><dependency><groupId>org.springframework.boot</groupId>"
                + "<artifactId>spring-boot-starter-undertow</artifactId></dependency></dependencies></project>\n");
        write(dir, "real/src/main/java/demo/A.java", "package demo;\nimport javax.annotation.PostConstruct;\nclass A {}\n");
        Path linkDir = Files.createSymbolicLink(dir.resolve("linked-dir"), dir.resolve("real"));
        Path linkFile = Files.createSymbolicLink(dir.resolve("linked.java"), dir.resolve("real/src/main/java/demo/A.java"));
        Path broken = Files.createSymbolicLink(dir.resolve("broken.java"), dir.resolve("does-not-exist.java"));
        Path linkPom = Files.createSymbolicLink(dir.resolve("linked-pom.xml"), dir.resolve("real/pom.xml"));
        assertTrue(Files.exists(linkDir) && Files.exists(linkFile) && Files.exists(linkPom));
        assertFalse(Files.exists(broken));
        ProjectScan project = ProjectLoader.load(dir);
        assertEquals(List.of("real/pom.xml", "real/src/main/java/demo/A.java"), project.files().stream().map(SourceFile::relativePath).toList());
        assertTrue(project.unreadable().isEmpty(), "links are skips, not read failures");
        ScanResult result = scan(dir);
        assertEquals(List.of("SB4-003@1"), keys(result, "real/pom.xml"));
        assertEquals(List.of("JDK-012@2", "SB4-024@2"), keys(result, "real/src/main/java/demo/A.java"), "only the real file is scanned, once");
    }

    @Test
    void symbolicLinkAsScanRootIsResolvedInsteadOfSilentlyReturningNoFindings() throws IOException {
        // 回归 S1：扫描根目录是符号链接时 walkFileTree 按 NOFOLLOW 跳过根，导致静默 0 findings、exit 0。
        write(dir, "releases/v2.1/pom.xml", "<project><dependencies><dependency><groupId>org.springframework.boot</groupId>"
                + "<artifactId>spring-boot-starter-undertow</artifactId></dependency></dependencies></project>\n");
        Path link = Files.createSymbolicLink(dir.resolve("latest"), dir.resolve("releases/v2.1"));
        ProjectScan project = ProjectLoader.load(link);
        assertEquals(dir.resolve("releases/v2.1").toRealPath(), project.root());
        assertEquals(List.of("pom.xml"), project.files().stream().map(SourceFile::relativePath).toList());
        ScanResult result = scan(link);
        assertEquals(List.of("SB4-003@1"), keys(result, "pom.xml"));
        assertTrue(result.unreadable().isEmpty());
    }

    @Test
    void overflowingVersionNumbersDegradeToUnknownInsteadOfAbortingTheScan() throws IOException {
        // 回归 S3：Java/Gradle 版本号整数溢出（NumberFormatException）曾让整次扫描崩溃且不产出 findings.json。
        write(dir, "pom.xml", "<project><properties><java.version>99999999999</java.version></properties></project>\n");
        write(dir, "build.gradle", "java { toolchain { languageVersion = JavaLanguageVersion.of(99999999999) } }\n"
                + "dependencies { implementation(\"org.springframework.boot:spring-boot-starter-web\") }\n");
        write(dir, "Dockerfile", "FROM openjdk:8u212-jre-alpine\n");
        ScanResult result = scan(dir);
        assertEquals(List.of("JDK-019@1"), keys(result, "Dockerfile"), "the image pin is still reported; overflowing pins are unknown, not fatal");
        assertTrue(result.unreadable().isEmpty());
    }

    @Test
    void unreadableEntriesAreSkippedListedAndNeverAbortTheScan() throws IOException {
        Path secret = write(dir, "secret/pom.xml", "<project><dependencies><dependency><groupId>org.springframework.boot</groupId>"
                + "<artifactId>spring-boot-starter-hateoas</artifactId></dependency></dependencies></project>\n");
        Path unreadableFile = write(dir, "src/main/resources/application.properties", "spring.mvc.locale=de\n");
        write(dir, "pom.xml", "<project><dependencies><dependency><groupId>org.springframework.boot</groupId>"
                + "<artifactId>spring-boot-starter-undertow</artifactId></dependency></dependencies></project>\n");
        secret.getParent().toFile().setExecutable(false, false);
        secret.getParent().toFile().setReadable(false, false);
        unreadableFile.toFile().setReadable(false, false);
        try {
            // root (containers, CI images) bypass permission bits: the test can only exercise the failure path as a plain user
            assumeTrue(!Files.isReadable(unreadableFile), "file permission bits are enforced");
            assumeTrue(!Files.isReadable(secret), "directory permission bits are enforced");
            ScanResult result = scan(dir);
            assertEquals(List.of("SB4-003@1"), keys(result, "pom.xml"), "the rest of the tree is still scanned");
            assertTrue(keys(result, "secret/pom.xml").isEmpty());
            assertEquals(2, result.unreadable().size(), result.unreadable().toString());
            assertTrue(result.unreadable().contains("secret (AccessDeniedException)"), result.unreadable().toString());
            assertTrue(result.unreadable().contains("src/main/resources/application.properties (AccessDeniedException)"), result.unreadable().toString());
        } finally {
            secret.getParent().toFile().setReadable(true, false);
            secret.getParent().toFile().setExecutable(true, false);
            unreadableFile.toFile().setReadable(true, false);
        }
    }

    @Test
    void crlfLineEndingsKeepEveryLineNumberOfEveryKind() throws IOException {
        Path repo = RepoRoot.locate();
        for (String sample : List.of("boot32-vulnerable", "jdk8-legacy-service", "gradle-boot3-service")) {
            Path base = repo.resolve("samples").resolve(sample);
            Path lf = dir.resolve(sample + "-lf");
            Path crlf = dir.resolve(sample + "-crlf");
            List<Path> files;
            try (Stream<Path> walk = Files.walk(base)) {
                files = walk.filter(Files::isRegularFile).toList();
            }
            for (Path file : files) {
                String relative = base.relativize(file).toString();
                String lfText = new String(Files.readAllBytes(file), StandardCharsets.UTF_8).replace("\r\n", "\n");
                write(lf, relative, lfText, StandardCharsets.UTF_8);
                write(crlf, relative, lfText.replace("\n", "\r\n"), StandardCharsets.UTF_8);
            }
            List<String> expected = fingerprint(scan(lf));
            assertFalse(expected.isEmpty(), "fixture must produce findings: " + sample);
            ScanResult crlfResult = scan(crlf);
            for (Finding f : crlfResult.findings()) {
                assertFalse(f.snippet().contains("\r"), "no CR leaks into snippets: " + f.snippet());
            }
            assertEquals(expected, fingerprint(crlfResult), sample + ": CRLF findings differ from LF findings");
            assertTrue(crlfResult.unreadable().isEmpty());
        }
    }

    /** Rule, file, line, severity and message of every finding, in scan order. */
    static List<String> fingerprint(ScanResult result) {
        List<String> out = new ArrayList<>();
        for (Finding f : result.findings()) {
            out.add(f.rule().id() + " " + f.file() + ":" + f.line() + " " + f.severity() + " " + f.message());
        }
        return out;
    }
}
