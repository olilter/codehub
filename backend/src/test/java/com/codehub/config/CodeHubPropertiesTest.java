package com.codehub.config;

import com.codehub.common.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CodeHubPropertiesTest {

    @Test
    void normalRelativePathAllowed(@TempDir Path root) {
        CodeHubProperties props = new CodeHubProperties();
        props.setRepoRoot(root.toString());
        File dir = props.resolveRepoDir("1/demo.git");
        assertTrue(dir.toPath().normalize().startsWith(root.toAbsolutePath().normalize()));
    }

    @Test
    void traversalPathRejected(@TempDir Path root) {
        CodeHubProperties props = new CodeHubProperties();
        props.setRepoRoot(root.toString());
        assertThrows(BizException.class, () -> props.resolveRepoDir("../../etc/passwd"));
    }

    @Test
    void absolutePathOutsideRootRejected(@TempDir Path root, @TempDir Path outside) {
        CodeHubProperties props = new CodeHubProperties();
        props.setRepoRoot(root.toString());
        assertThrows(BizException.class, () -> props.resolveRepoDir(outside.resolve("evil.git").toString()));
    }
}
