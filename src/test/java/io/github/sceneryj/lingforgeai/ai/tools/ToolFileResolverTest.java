package io.github.sceneryj.lingforgeai.ai.tools;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

class ToolFileResolverTest {

    @Test
    void resolveNormalRelativePath() {
        Path path = ToolFileResolver.resolveInProject(1L, "src/App.vue");
        Assertions.assertTrue(path.toString().contains("vue_project_1"));
        Assertions.assertTrue(path.toString().endsWith("src/App.vue"));
    }

    @Test
    void rejectPathTraversal() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> ToolFileResolver.resolveInProject(1L, "../secret.txt"));
    }

    @Test
    void rejectAbsolutePath() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> ToolFileResolver.resolveInProject(1L, "/tmp/secret.txt"));
    }
}
