package com.codehub.service;

import com.codehub.common.BizException;
import com.codehub.config.CodeHubProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GitBrowseServiceNormalizePathTest {

    private final GitBrowseService svc = new GitBrowseService(new CodeHubProperties());

    @Test
    void legalPathsNormalized() {
        assertEquals("", svc.normalizePath(null));
        assertEquals("", svc.normalizePath("  "));
        assertEquals("src/main/App.java", svc.normalizePath("/src/main/App.java/"));
        assertEquals("src/a.txt", svc.normalizePath("src\\a.txt"));
        assertEquals("foo..bar", svc.normalizePath("foo..bar"));
        assertEquals("a b.txt", svc.normalizePath("a b.txt"));
    }

    @Test
    void dangerousPathsRejected() {
        assertThrows(BizException.class, () -> svc.normalizePath("../x"));
        assertThrows(BizException.class, () -> svc.normalizePath("a/../../b"));
        assertThrows(BizException.class, () -> svc.normalizePath("a//b"));
        assertThrows(BizException.class, () -> svc.normalizePath("./x"));
        assertThrows(BizException.class, () -> svc.normalizePath("a\0b"));
    }
}
