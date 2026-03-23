package org.example.bytebuddy.conf;

import org.junit.jupiter.api.Test;

import java.net.URL;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PremainLoaderConfTest {

    @Test
    void parseDirectives() {
        URL configUrl = getClass().getClassLoader().getResource("test-directives.yaml");
        assertNotNull(configUrl);

        PremainLoaderConf conf = new PremainLoaderConf();
        conf.parseDirectives(configUrl);

        assertEquals(List.of("/path/to/foo.jar", "/path/to/bar.jar", "/path/to/baz.jar"), conf.getClasspathUrls());
        assertEquals(List.of("/path/to/boot.jar"), conf.getBootClasspathUrls());
        assertEquals(List.of("/repo1", "/repo2"), conf.getJarSearchDirs());
    }

    @Test
    void parseDirectives_empty() {
        URL configUrl = getClass().getClassLoader().getResource("test-directives-empty.yaml");
        assertNotNull(configUrl);

        PremainLoaderConf conf = new PremainLoaderConf();
        conf.parseDirectives(configUrl);

        assertTrue(conf.getClasspathUrls().isEmpty());
        assertTrue(conf.getBootClasspathUrls().isEmpty());
        assertTrue(conf.getJarSearchDirs().isEmpty());
    }
}
