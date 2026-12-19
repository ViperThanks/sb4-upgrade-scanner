package io.quietstack.sb4;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionTest {

    @Test
    void versionConstantMatchesTheMavenProjectVersion() throws IOException {
        Path root = RepoRoot.locate();
        String pom = Files.readString(root.resolve("pom.xml"), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("<version>(\\d+\\.\\d+\\.\\d+)</version>").matcher(pom);
        assertTrue(matcher.find(), "project version not found in pom.xml");
        assertEquals(matcher.group(1), Version.VERSION, "Version.VERSION must track the Maven version");
        assertEquals("sb4-upgrade-scanner 0.2.0", Version.toolVersion());
    }

    @Test
    void factsTableDumpsMarkdown() {
        String md = io.quietstack.sb4.rules.Facts.markdown();
        assertTrue(md.contains("Verified on: " + io.quietstack.sb4.rules.Facts.VERIFIED_ON));
        assertTrue(md.contains("spring.mvc.static-path-pattern"));
        assertTrue(md.contains("tools.jackson.databind"));
        assertTrue(md.contains("## JVM flags removed before JDK 21"));
        assertTrue(md.contains("refuses to start (Unrecognized VM option)"));
        assertEquals(true, io.quietstack.sb4.rules.Facts.REMOVED_JVM_FLAGS.get("UseConcMarkSweepGC").fatal());
        assertEquals(false, io.quietstack.sb4.rules.Facts.REMOVED_JVM_FLAGS.get("PrintGCDetails").fatal(), "accepted with a warning on JDK 25");
        assertEquals("spring.web.resources.cache.cachecontrol.max-age", io.quietstack.sb4.rules.Facts.movedProperty("spring.resources.cache.cachecontrol.max-age"));
        assertEquals("", io.quietstack.sb4.rules.Facts.movedProperty("spring.mvc.pathmatch.matching-strategy"));
        assertEquals(null, io.quietstack.sb4.rules.Facts.movedProperty("server.port"));
    }
}
